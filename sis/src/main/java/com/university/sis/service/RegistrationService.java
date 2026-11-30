package com.university.sis.service;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Registration engine: add/drop, prerequisite and hold enforcement, schedule conflicts,
 * seat capacity and the FIFO waitlist with automatic promotion (UC-02 .. UC-05).
 */
@Service
@Transactional
public class RegistrationService {

    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final HoldRepository holds;
    private final WaiverRepository waivers;
    private final WaitlistEntryRepository waitlist;
    private final TermSettings termSettings;
    private final AuditService audit;
    private final NotificationService notifications;
    private final LmsRosterPublisher lms;

    public RegistrationService(StudentRepository students, CourseRepository courses, EnrollmentRepository enrollments,
                               HoldRepository holds, WaiverRepository waivers, WaitlistEntryRepository waitlist,
                               TermSettings termSettings, AuditService audit, NotificationService notifications,
                               LmsRosterPublisher lms) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
        this.holds = holds;
        this.waivers = waivers;
        this.waitlist = waitlist;
        this.termSettings = termSettings;
        this.audit = audit;
        this.notifications = notifications;
        this.lms = lms;
    }

    // ---------------------------------------------------------------- UC-02 Register

    public Enrollment processRegistration(String studentId, String courseCode, String actor) {
        Student student = findStudent(studentId);
        Course course = findOfferedCourse(courseCode);
        requireAddDropOpen();

        if (isEnrolled(studentId, courseCode)) {
            throw SisException.blocked("You are already enrolled in " + courseCode + ".");
        }
        requireNotAlreadyPassed(studentId, courseCode);
        checkEligibility(student, course);
        if (course.isFull()) {
            throw SisException.blocked("Course full: " + courseCode + " has no open seats. You can join the waitlist.");
        }

        Enrollment e = enroll(student, course);
        // A student who registers directly no longer needs their waitlist spot.
        waitlist.findByCourseCodeAndStudentId(courseCode, studentId).ifPresent(w -> {
            waitlist.delete(w);
            reindexWaitlist(courseCode);
        });
        audit.record(actor, "REGISTER", studentId + " registered for " + courseCode);
        return e;
    }

    // ---------------------------------------------------------------- UC-03 Drop

    public void processDrop(String studentId, String courseCode, String actor) {
        findStudent(studentId);
        requireAddDropOpen();
        Enrollment e = enrollments.findFirstByStudentIdAndCourseCodeAndStatus(studentId, courseCode, EnrollmentStatus.ENROLLED)
                .orElseThrow(() -> SisException.notFound("You are not enrolled in " + courseCode + "."));
        Course course = courses.findById(courseCode).orElseThrow(() -> SisException.notFound("Course " + courseCode + " not found."));

        e.setStatus(EnrollmentStatus.DROPPED);
        course.decrementEnrollment();
        audit.record(actor, "DROP", studentId + " dropped " + courseCode);
        lms.publish(courseCode, studentId, "REMOVE");

        processWaitlistPromotion(courseCode);
    }

    // ---------------------------------------------------------------- UC-04 Join waitlist

    public WaitlistEntry joinWaitlist(String studentId, String courseCode, String actor) {
        Student student = findStudent(studentId);
        Course course = findOfferedCourse(courseCode);
        requireAddDropOpen();

        if (isEnrolled(studentId, courseCode)) {
            throw SisException.blocked("You are already enrolled in " + courseCode + ".");
        }
        if (waitlist.findByCourseCodeAndStudentId(courseCode, studentId).isPresent()) {
            throw SisException.blocked("You are already on the waitlist for " + courseCode + ".");
        }
        requireNotAlreadyPassed(studentId, courseCode);
        if (!course.isFull()) {
            throw SisException.blocked(courseCode + " still has open seats. Register instead of joining the waitlist.");
        }
        requireNoActiveHolds(studentId);
        requirePrerequisites(student, course);

        int position = (int) waitlist.countByCourseCode(courseCode) + 1;
        WaitlistEntry entry = waitlist.save(new WaitlistEntry(courseCode, studentId, position));
        audit.record(actor, "WAITLIST_JOIN", studentId + " joined waitlist for " + courseCode + " at position " + position);
        return entry;
    }

    public void leaveWaitlist(String studentId, String courseCode, String actor) {
        WaitlistEntry entry = waitlist.findByCourseCodeAndStudentId(courseCode, studentId)
                .orElseThrow(() -> SisException.notFound("You are not on the waitlist for " + courseCode + "."));
        waitlist.delete(entry);
        reindexWaitlist(courseCode);
        audit.record(actor, "WAITLIST_LEAVE", studentId + " left waitlist for " + courseCode);
    }

    // ---------------------------------------------------------------- UC-05 Waitlist promotion

    /**
     * Fills open seats from the head of the waitlist. A student who is no longer eligible
     * (new hold, missing prerequisite, time conflict) is skipped and flagged in the audit log,
     * and keeps their place so an administrator can review it.
     *
     * @return ids of the students who were enrolled
     */
    public List<String> processWaitlistPromotion(String courseCode) {
        Course course = courses.findById(courseCode).orElseThrow(() -> SisException.notFound("Course " + courseCode + " not found."));
        List<String> promoted = new ArrayList<>();

        for (WaitlistEntry entry : waitlist.findByCourseCodeOrderByPosition(courseCode)) {
            if (course.isFull()) break;
            Student student = students.findById(entry.getStudentId()).orElse(null);
            if (student == null) {
                waitlist.delete(entry);
                continue;
            }
            try {
                checkEligibility(student, course);
            } catch (SisException ex) {
                audit.record("system", "WAITLIST_SKIPPED",
                        student.getId() + " skipped for " + courseCode + " (needs review): " + ex.getMessage());
                continue;
            }
            enroll(student, course);
            waitlist.delete(entry);
            promoted.add(student.getId());
            notifications.notify(student.getId(), "A seat opened in " + courseCode + " " + course.getTitle()
                    + ". You were moved from the waitlist and are now enrolled.");
            audit.record("system", "WAITLIST_PROMOTE", student.getId() + " promoted into " + courseCode);
        }
        waitlist.flush();
        reindexWaitlist(courseCode);
        return promoted;
    }

    // ---------------------------------------------------------------- Checks

    /** Holds, prerequisites (or a waiver) and schedule conflicts, in the order given in UC-02. */
    public void checkEligibility(Student student, Course course) {
        requireNoActiveHolds(student.getId());
        requirePrerequisites(student, course);
        Course conflict = findScheduleConflict(student.getId(), course);
        if (conflict != null) {
            throw SisException.blocked("Registration blocked: schedule conflict with " + conflict.getCode()
                    + " (" + conflict.getDays() + " " + conflict.getTime() + ").");
        }
    }

    public boolean checkScheduleConflict(String studentId, String courseCode) {
        Course course = courses.findById(courseCode).orElseThrow(() -> SisException.notFound("Course " + courseCode + " not found."));
        return findScheduleConflict(studentId, course) != null;
    }

    public Course findScheduleConflict(String studentId, Course candidate) {
        for (Enrollment e : enrollments.findByStudentIdAndStatus(studentId, EnrollmentStatus.ENROLLED)) {
            if (e.getCourseCode().equals(candidate.getCode())) continue;
            Course enrolled = courses.findById(e.getCourseCode()).orElse(null);
            if (enrolled != null && enrolled.conflictsWith(candidate)) return enrolled;
        }
        return null;
    }

    public Set<String> passedCourses(String studentId) {
        return enrollments.findByStudentIdAndStatus(studentId, EnrollmentStatus.COMPLETED).stream()
                .filter(Enrollment::isPassed)
                .map(Enrollment::getCourseCode)
                .collect(Collectors.toSet());
    }

    public List<Hold> activeHolds(String studentId) {
        return holds.findByStudentIdAndActiveTrue(studentId);
    }

    public boolean isEnrolled(String studentId, String courseCode) {
        return enrollments.findFirstByStudentIdAndCourseCodeAndStatus(studentId, courseCode, EnrollmentStatus.ENROLLED).isPresent();
    }

    private void requireNotAlreadyPassed(String studentId, String courseCode) {
        if (passedCourses(studentId).contains(courseCode)) {
            throw SisException.blocked("You have already passed " + courseCode + " and cannot register for it again.");
        }
    }

    private void requireNoActiveHolds(String studentId) {
        List<Hold> active = activeHolds(studentId);
        if (!active.isEmpty()) {
            String list = active.stream().map(h -> h.getType() + ": " + h.getDetails()).collect(Collectors.joining("; "));
            throw SisException.blocked("Action restricted due to active account hold. " + list);
        }
    }

    private void requirePrerequisites(Student student, Course course) {
        List<String> missing = course.missingPrerequisites(passedCourses(student.getId()));
        if (!missing.isEmpty() && !waivers.existsByStudentIdAndCourseCode(student.getId(), course.getCode())) {
            throw SisException.blocked("Registration blocked: Prerequisite " + String.join(", ", missing) + " not passed.");
        }
    }

    private void requireAddDropOpen() {
        if (!termSettings.isAddDropOpen()) {
            throw SisException.blocked("The add/drop period ended on " + termSettings.getAddDropDeadline()
                    + ". Please contact your academic advisor about a late change.");
        }
    }

    private Enrollment enroll(Student student, Course course) {
        course.incrementEnrollment();
        Enrollment e = enrollments.save(new Enrollment(student.getId(), course.getCode(), course.getTerm(), EnrollmentStatus.ENROLLED, null));
        lms.publish(course.getCode(), student.getId(), "ADD");
        return e;
    }

    private void reindexWaitlist(String courseCode) {
        int pos = 1;
        for (WaitlistEntry w : waitlist.findByCourseCodeOrderByPosition(courseCode)) {
            w.updatePosition(pos++);
        }
    }

    private Student findStudent(String studentId) {
        return students.findById(studentId).orElseThrow(() -> SisException.notFound("Student " + studentId + " not found."));
    }

    private Course findOfferedCourse(String courseCode) {
        Course course = courses.findById(courseCode).orElseThrow(() -> SisException.notFound("Course " + courseCode + " not found."));
        if (course.isArchived() || !termSettings.getCurrentTerm().equals(course.getTerm())) {
            throw SisException.blocked(courseCode + " is not offered in " + termSettings.getCurrentTerm() + ".");
        }
        return course;
    }
}
