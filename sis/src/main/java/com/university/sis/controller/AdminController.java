package com.university.sis.controller;

import com.university.sis.model.*;
import com.university.sis.repository.CourseRepository;
import com.university.sis.security.AuthSession;
import com.university.sis.security.RequiresRole;
import com.university.sis.service.*;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** Administrator console API: students, holds, waivers, grades, course catalog and audit log. */
@RestController
@RequiresRole(AuthSession.Role.ADMIN)
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final AuditService audit;
    private final CourseRepository courses;

    public AdminController(AdminService admin, AuditService audit, CourseRepository courses) {
        this.admin = admin;
        this.audit = audit;
        this.courses = courses;
    }

    public record HoldRequest(String type, String details) {}
    public record WaiverRequest(String courseCode, String reason) {}
    public record GradeRequest(String grade) {}

    // ---- students

    @GetMapping("/students")
    public List<Student> searchStudents(@RequestParam(required = false) String q) {
        return admin.searchStudents(q);
    }

    @GetMapping("/students/{id}")
    public Map<String, Object> studentRecord(@PathVariable String id) {
        AdminService.StudentRecord r = admin.getStudentRecord(id);
        List<Map<String, Object>> enrollmentRows = new ArrayList<>();
        for (Enrollment e : r.enrollments()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", e.getId());
            row.put("courseCode", e.getCourseCode());
            row.put("title", courses.findById(e.getCourseCode()).map(Course::getTitle).orElse(""));
            row.put("term", e.getTerm());
            row.put("status", e.getStatus());
            row.put("grade", e.getGrade());
            enrollmentRows.add(row);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("student", r.student());
        m.put("holds", r.holds());
        m.put("waivers", r.waivers());
        m.put("enrollments", enrollmentRows);
        m.put("waitlist", r.waitlist());
        return m;
    }

    @PutMapping("/students/{id}")
    public Student updateProfile(@PathVariable String id, @RequestBody AdminService.ProfileUpdate update,
                                 @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return admin.updateProfile(id, update, s.userId());
    }

    @PutMapping("/enrollments/{id}/grade")
    public Enrollment enterGrade(@PathVariable Long id, @RequestBody GradeRequest req,
                                 @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return admin.enterGrade(id, req.grade(), s.userId());
    }

    // ---- holds and waivers

    @PostMapping("/students/{id}/holds")
    public Hold placeHold(@PathVariable String id, @RequestBody HoldRequest req,
                          @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return admin.placeHold(id, req.type(), req.details(), s.userId());
    }

    @PostMapping("/holds/{holdId}/lift")
    public Hold liftHold(@PathVariable Long holdId, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return admin.liftHold(holdId, s.userId());
    }

    @PostMapping("/students/{id}/waivers")
    public Waiver approveWaiver(@PathVariable String id, @RequestBody WaiverRequest req,
                                @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return admin.approveWaiver(id, req.courseCode(), req.reason(), s.userId());
    }

    // ---- course catalog

    @GetMapping("/courses")
    public List<Map<String, Object>> allCourses() {
        return admin.allCourses().stream().map(c -> {
            Map<String, Object> m = CourseController.courseView(c);
            m.put("archived", c.isArchived());
            return m;
        }).toList();
    }

    @PostMapping("/courses")
    public Map<String, Object> createCourse(@RequestBody Course course, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return CourseController.courseView(admin.createCourse(course, s.userId()));
    }

    @PutMapping("/courses/{code}")
    public Map<String, Object> updateCourse(@PathVariable String code, @RequestBody Course course,
                                            @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return CourseController.courseView(admin.updateCourse(code, course, s.userId()));
    }

    @PostMapping("/courses/{code}/archive")
    public Map<String, Object> archiveCourse(@PathVariable String code, @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession s) {
        return CourseController.courseView(admin.archiveCourse(code, s.userId()));
    }

    // ---- audit

    @GetMapping("/audit")
    public List<AuditLog> auditLog() {
        return audit.recent();
    }
}
