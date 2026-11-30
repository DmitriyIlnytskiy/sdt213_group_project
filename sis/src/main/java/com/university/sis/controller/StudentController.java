package com.university.sis.controller;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import com.university.sis.security.AuthSession;
import com.university.sis.security.RequiresRole;
import com.university.sis.service.*;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Student self-service. Every endpoint works on the logged-in student's own records;
 * the student ID always comes from the session, never from the request.
 */
@RestController
@RequiresRole(AuthSession.Role.STUDENT)
@RequestMapping("/api/student")
public class StudentController {
    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final WaitlistEntryRepository waitlist;
    private final RegistrationService registration;
    private final TranscriptService transcripts;
    private final DegreeAuditEngine degreeAudit;
    private final NotificationService notifications;
    private final TermSettings termSettings;

    public StudentController(StudentRepository students, CourseRepository courses, EnrollmentRepository enrollments,
                             WaitlistEntryRepository waitlist, RegistrationService registration, TranscriptService transcripts,
                             DegreeAuditEngine degreeAudit, NotificationService notifications, TermSettings termSettings) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
        this.waitlist = waitlist;
        this.registration = registration;
        this.transcripts = transcripts;
        this.degreeAudit = degreeAudit;
        this.notifications = notifications;
        this.termSettings = termSettings;
    }

    public record CourseRequest(String courseCode) {}

    @GetMapping("/me")
    public Map<String, Object> me(@RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        Transcript t = transcripts.buildTranscript(s.userId());
        Student student = students.findById(s.userId()).orElseThrow();
        List<Hold> holds = registration.activeHolds(s.userId());

        String registrationStatus;
        if (!termSettings.isAddDropOpen()) registrationStatus = "Closed";
        else if (!holds.isEmpty()) registrationStatus = "Blocked by hold";
        else registrationStatus = "Open";

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("student", student);
        m.put("gpa", t.getCumulativeGpa());
        m.put("earnedCredits", t.getTotalEarnedCredits());
        m.put("creditsRequired", DegreeAuditEngine.TOTAL_REQUIRED);
        m.put("registrationStatus", registrationStatus);
        m.put("currentTerm", termSettings.getCurrentTerm());
        m.put("addDropDeadline", termSettings.getAddDropDeadline().toString());
        m.put("activeHolds", holds);
        m.put("notifications", notifications.forStudent(s.userId()));
        return m;
    }

    @GetMapping("/schedule")
    public Map<String, Object> schedule(@RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        List<Map<String, Object>> rows = new ArrayList<>();
        List<Course> enrolled = new ArrayList<>();
        double totalCredits = 0;
        for (Enrollment e : enrollments.findByStudentIdAndStatus(s.userId(), EnrollmentStatus.ENROLLED)) {
            Course c = courses.findById(e.getCourseCode()).orElse(null);
            if (c == null) continue;
            enrolled.add(c);
            totalCredits += c.getCredits();
            Map<String, Object> row = CourseController.courseView(c);
            row.put("enrollmentId", e.getId());
            rows.add(row);
        }
        List<String> conflicts = new ArrayList<>();
        for (int i = 0; i < enrolled.size(); i++) {
            for (int j = i + 1; j < enrolled.size(); j++) {
                if (enrolled.get(i).conflictsWith(enrolled.get(j))) {
                    conflicts.add(enrolled.get(i).getCode() + " overlaps " + enrolled.get(j).getCode());
                }
            }
        }
        List<Map<String, Object>> wl = new ArrayList<>();
        for (WaitlistEntry w : waitlist.findByStudentId(s.userId())) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("courseCode", w.getCourseCode());
            row.put("title", courses.findById(w.getCourseCode()).map(Course::getTitle).orElse(""));
            row.put("position", w.getPosition());
            wl.add(row);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("term", termSettings.getCurrentTerm());
        m.put("courses", rows);
        m.put("totalCredits", totalCredits);
        m.put("conflicts", conflicts);
        m.put("waitlist", wl);
        m.put("addDropOpen", termSettings.isAddDropOpen());
        m.put("addDropDeadline", termSettings.getAddDropDeadline().toString());
        return m;
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody CourseRequest req, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        registration.processRegistration(s.userId(), req.courseCode(), s.userId());
        Course c = courses.findById(req.courseCode()).orElseThrow();
        return Map.of("success", true, "message", "Registered for " + c.getCode() + " " + c.getTitle()
                + ". Prerequisites met, seat reserved (" + c.getEnrolledSeats() + "/" + c.getMaxSeats() + "), no schedule conflicts.");
    }

    @PostMapping("/drop")
    public Map<String, Object> drop(@RequestBody CourseRequest req, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        registration.processDrop(s.userId(), req.courseCode(), s.userId());
        return Map.of("success", true, "message", "Dropped " + req.courseCode() + ".");
    }

    @PostMapping("/waitlist")
    public Map<String, Object> joinWaitlist(@RequestBody CourseRequest req, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        WaitlistEntry w = registration.joinWaitlist(s.userId(), req.courseCode(), s.userId());
        return Map.of("success", true, "message", "Added to the waitlist for " + req.courseCode() + " at position " + w.getPosition() + ".");
    }

    @DeleteMapping("/waitlist/{courseCode}")
    public Map<String, Object> leaveWaitlist(@PathVariable String courseCode, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        registration.leaveWaitlist(s.userId(), courseCode, s.userId());
        return Map.of("success", true, "message", "Removed from the waitlist for " + courseCode + ".");
    }

    @GetMapping("/transcript")
    public Map<String, Object> transcript(@RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("transcript", transcripts.buildTranscript(s.userId()));
        m.put("degreeProgress", degreeAudit.evaluateProgress(s.userId()));
        m.put("officialBlocked", !registration.activeHolds(s.userId()).isEmpty());
        return m;
    }

    @GetMapping(value = "/transcript/document", produces = MediaType.TEXT_HTML_VALUE)
    public String transcriptDocument(@RequestParam(defaultValue = "false") boolean official,
                                     @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return transcripts.renderTranscriptHtml(s.userId(), official, s.userId());
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Object> markRead(@PathVariable Long id, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        notifications.markRead(s.userId(), id);
        return Map.of("success", true);
    }
}
