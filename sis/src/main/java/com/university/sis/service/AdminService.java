package com.university.sis.service;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Administrator operations: course catalog (UC-07), holds and waivers (UC-08),
 * student profiles and grades (UC-09). Every change is written to the audit log.
 */
@Service
@Transactional
public class AdminService {

    public static final Set<String> HOLD_TYPES = Set.of("Financial", "Academic", "Disciplinary");

    public record StudentRecord(Student student, List<Hold> holds, List<Waiver> waivers,
                                List<Enrollment> enrollments, List<WaitlistEntry> waitlist) {}

    public record ProfileUpdate(String name, String email, String program, String advisor, String academicStanding) {}

    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final HoldRepository holds;
    private final WaiverRepository waivers;
    private final WaitlistEntryRepository waitlist;
    private final RegistrationService registration;
    private final TranscriptService transcripts;
    private final AuditService audit;
    private final TermSettings termSettings;

    public AdminService(StudentRepository students, CourseRepository courses, EnrollmentRepository enrollments,
                        HoldRepository holds, WaiverRepository waivers, WaitlistEntryRepository waitlist,
                        RegistrationService registration, TranscriptService transcripts, AuditService audit,
                        TermSettings termSettings) {
        this.termSettings = termSettings;
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
        this.holds = holds;
        this.waivers = waivers;
        this.waitlist = waitlist;
        this.registration = registration;
        this.transcripts = transcripts;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- Students (UC-09)

    public List<Student> searchStudents(String query) {
        if (query == null || query.isBlank()) return students.findAll();
        String q = query.trim();
        Optional<Student> byId = students.findById(q);
        return byId.map(List::of).orElseGet(() -> students.findByNameContainingIgnoreCase(q));
    }

    public StudentRecord getStudentRecord(String studentId) {
        Student s = findStudent(studentId);
        transcripts.buildTranscript(studentId); // refreshes GPA / credits on the profile
        return new StudentRecord(s, holds.findByStudentId(studentId), waivers.findByStudentId(studentId),
                enrollments.findByStudentId(studentId), waitlist.findByStudentId(studentId));
    }

    public Student updateProfile(String studentId, ProfileUpdate update, String adminId) {
        Student s = findStudent(studentId);
        if (update.name() != null && !update.name().isBlank()) s.setName(update.name().trim());
        if (update.email() != null) s.setEmail(update.email().trim());
        if (update.program() != null) s.setProgram(update.program().trim());
        if (update.advisor() != null) s.setAdvisor(update.advisor().trim());
        if (update.academicStanding() != null) s.setAcademicStanding(update.academicStanding().trim());
        audit.record(adminId, "PROFILE_UPDATE", "Updated profile of " + studentId + ": program=" + s.getProgram()
                + ", advisor=" + s.getAdvisor() + ", standing=" + s.getAcademicStanding());
        return s;
    }

    /** Records a final grade; the enrollment becomes part of the transcript. */
    public Enrollment enterGrade(Long enrollmentId, String grade, String adminId) {
        if (!Enrollment.isValidGrade(grade)) throw SisException.badRequest("Invalid grade: " + grade);
        Enrollment e = enrollments.findById(enrollmentId)
                .orElseThrow(() -> SisException.notFound("Enrollment " + enrollmentId + " not found."));
        if (e.getStatus() == EnrollmentStatus.DROPPED) throw SisException.badRequest("Cannot grade a dropped course.");
        String old = e.getGrade();
        e.setGrade(grade);
        e.setStatus(EnrollmentStatus.COMPLETED);
        transcripts.buildTranscript(e.getStudentId());
        audit.record(adminId, "GRADE_UPDATE", e.getStudentId() + " " + e.getCourseCode() + ": " + old + " -> " + grade);
        return e;
    }

    // ---------------------------------------------------------------- Holds and waivers (UC-08)

    public Hold placeHold(String studentId, String type, String details, String adminId) {
        findStudent(studentId);
        if (type == null || !HOLD_TYPES.contains(type)) throw SisException.badRequest("Hold type must be one of " + HOLD_TYPES);
        if (details == null || details.isBlank()) throw SisException.badRequest("Please describe the reason for the hold.");
        Hold h = new Hold(studentId, type, details.trim());
        h.placeHold(adminId);
        h = holds.save(h);
        audit.record(adminId, "HOLD_PLACE", type + " hold on " + studentId + ": " + details.trim());
        return h;
    }

    public Hold liftHold(Long holdId, String adminId) {
        Hold h = holds.findById(holdId).orElseThrow(() -> SisException.notFound("Hold " + holdId + " not found."));
        if (!h.isActive()) throw SisException.badRequest("This hold has already been lifted.");
        h.liftHold(adminId);
        audit.record(adminId, "HOLD_LIFT", h.getType() + " hold lifted for " + h.getStudentId() + ": " + h.getDetails());
        return h;
    }

    public Waiver approveWaiver(String studentId, String courseCode, String reason, String adminId) {
        findStudent(studentId);
        courses.findById(courseCode).orElseThrow(() -> SisException.notFound("Course " + courseCode + " not found."));
        if (waivers.existsByStudentIdAndCourseCode(studentId, courseCode)) {
            throw SisException.blocked("A waiver for " + courseCode + " already exists for this student.");
        }
        Waiver w = waivers.save(new Waiver(studentId, courseCode, adminId, reason));
        audit.record(adminId, "WAIVER_APPROVE", "Prerequisite waiver for " + studentId + " on " + courseCode
                + (reason == null || reason.isBlank() ? "" : " (" + reason + ")"));
        return w;
    }

    // ---------------------------------------------------------------- Course catalog (UC-07)

    /** Current-term offerings first, then past/other terms and archived courses, each by code. */
    public List<Course> allCourses() {
        List<Course> list = new ArrayList<>(courses.findAll());
        list.sort(Comparator.comparing((Course c) -> c.isArchived())
                .thenComparing(c -> !termSettings.getCurrentTerm().equals(c.getTerm()))
                .thenComparing(Course::getCode));
        return list;
    }

    public Course createCourse(Course input, String adminId) {
        if (input.getCode() == null || input.getCode().isBlank()) throw SisException.badRequest("Course code is required.");
        String code = input.getCode().trim().toUpperCase();
        if (code.length() > 15 || !COURSE_CODE.matcher(code).matches()) {
            throw SisException.badRequest("Course code must look like CS-301 (letters, digits and single hyphens, up to 15 characters).");
        }
        if (courses.existsById(code)) throw SisException.blocked("Course " + code + " already exists.");
        Course c = new Course();
        c.setCode(code);
        c.setEnrolledSeats(0);
        applyCourseFields(c, input);
        Course saved = courses.save(c);
        audit.record(adminId, "COURSE_CREATE", "Created " + code + " " + c.getTitle());
        return saved;
    }

    public Course updateCourse(String code, Course input, String adminId) {
        Course c = courses.findById(code).orElseThrow(() -> SisException.notFound("Course " + code + " not found."));
        int oldMax = c.getMaxSeats();
        applyCourseFields(c, input);
        if (c.getMaxSeats() < c.getEnrolledSeats()) {
            throw SisException.badRequest("Max seats (" + c.getMaxSeats() + ") cannot be lower than the "
                    + c.getEnrolledSeats() + " students already enrolled.");
        }
        audit.record(adminId, "COURSE_UPDATE", "Updated " + code + " (max seats " + oldMax + " -> " + c.getMaxSeats()
                + ", prerequisites " + c.getPrerequisites() + ")");
        if (c.getMaxSeats() > oldMax) {
            registration.processWaitlistPromotion(code); // capacity increase fills seats from the waitlist
        }
        return c;
    }

    /** Archiving hides a course from the catalog but keeps it for transcripts and history. */
    public Course archiveCourse(String code, String adminId) {
        Course c = courses.findById(code).orElseThrow(() -> SisException.notFound("Course " + code + " not found."));
        if (enrollments.countByCourseCodeAndStatus(code, EnrollmentStatus.ENROLLED) > 0) {
            throw SisException.blocked("Cannot archive " + code + " while students are enrolled. Drop or complete them first.");
        }
        c.setArchived(true);
        audit.record(adminId, "COURSE_ARCHIVE", "Archived " + code);
        return c;
    }

    private void applyCourseFields(Course c, Course in) {
        if (in.getTitle() == null || in.getTitle().isBlank()) throw SisException.badRequest("Course title is required.");
        if (in.getCredits() <= 0 || in.getCredits() > 10) throw SisException.badRequest("Credits must be between 0 and 10.");
        if (in.getMaxSeats() < 1) throw SisException.badRequest("Max seats must be at least 1.");
        if (in.getTerm() == null || in.getTerm().isBlank()) throw SisException.badRequest("Term is required, e.g. Fall 2026.");
        String days = normalizeDays(in.getDays());
        String time = normalizeTime(in.getTime());
        if ((days == null) != (time == null)) throw SisException.badRequest("Enter both the meeting days and the time, or neither.");
        List<String> prereqs = new ArrayList<>();
        if (in.getPrerequisites() != null) {
            for (String p : in.getPrerequisites()) {
                String code = p.trim().toUpperCase();
                if (code.isEmpty() || prereqs.contains(code)) continue;
                if (code.equals(c.getCode())) throw SisException.badRequest("A course cannot be its own prerequisite.");
                if (!courses.existsById(code)) throw SisException.badRequest("Prerequisite " + code + " is not a known course.");
                prereqs.add(code);
            }
        }
        c.setTitle(in.getTitle().trim());
        c.setInstructor(in.getInstructor());
        c.setDepartment(in.getDepartment());
        c.setCredits(in.getCredits());
        c.setMaxSeats(in.getMaxSeats());
        c.setDays(days);
        c.setTime(time);
        c.setRoom(in.getRoom());
        c.setTerm(in.getTerm().trim());
        c.setDescription(in.getDescription());
        if (in.getCategory() != null) c.setCategory(in.getCategory());
        c.setPrerequisites(prereqs);
    }

    private static final java.util.regex.Pattern COURSE_CODE = java.util.regex.Pattern.compile("[A-Z0-9]+(-[A-Z0-9]+)*");
    private static final List<String> WEEK_DAYS = List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun");

    /** "mon/wed" -> "Mon/Wed"; rejects unknown or repeated days. Blank -> null. */
    static String normalizeDays(String raw) {
        if (raw == null || raw.isBlank()) return null;
        List<String> result = new ArrayList<>();
        for (String part : raw.split("/")) {
            String d = part.trim();
            String match = WEEK_DAYS.stream().filter(w -> w.equalsIgnoreCase(d)).findFirst()
                    .orElseThrow(() -> SisException.badRequest("Days must be Mon, Tue, Wed, Thu, Fri, Sat or Sun separated by '/', e.g. Mon/Wed."));
            if (result.contains(match)) throw SisException.badRequest("Day " + match + " is listed twice.");
            result.add(match);
        }
        result.sort(java.util.Comparator.comparingInt(WEEK_DAYS::indexOf));
        return String.join("/", result);
    }

    /** "9:00 - 10:20" -> "09:00-10:20"; the start must be before the end. Blank -> null. */
    static String normalizeTime(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.split("-");
        try {
            if (parts.length != 2) throw new IllegalArgumentException();
            java.time.LocalTime start = java.time.LocalTime.parse(pad(parts[0].trim()));
            java.time.LocalTime end = java.time.LocalTime.parse(pad(parts[1].trim()));
            if (!start.isBefore(end)) throw SisException.badRequest("The class must end after it starts.");
            return start + "-" + end;
        } catch (SisException e) {
            throw e;
        } catch (RuntimeException e) {
            throw SisException.badRequest("Time must look like 10:00-11:20 (24-hour clock).");
        }
    }

    private static String pad(String t) { return t.length() == 4 ? "0" + t : t; }

    private Student findStudent(String studentId) {
        return students.findById(studentId).orElseThrow(() -> SisException.notFound("Student " + studentId + " not found."));
    }
}
