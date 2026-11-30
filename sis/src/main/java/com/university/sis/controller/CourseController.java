package com.university.sis.controller;

import com.university.sis.model.Course;
import com.university.sis.repository.CourseRepository;
import com.university.sis.repository.WaitlistEntryRepository;
import com.university.sis.security.AuthSession;
import com.university.sis.service.RegistrationService;
import com.university.sis.service.TermSettings;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** Course catalog search for the current term (UC-01). Available to students and administrators. */
@RestController
@RequestMapping("/api/courses")
public class CourseController {
    private final CourseRepository courses;
    private final WaitlistEntryRepository waitlist;
    private final RegistrationService registration;
    private final TermSettings termSettings;

    public CourseController(CourseRepository courses, WaitlistEntryRepository waitlist,
                            RegistrationService registration, TermSettings termSettings) {
        this.courses = courses;
        this.waitlist = waitlist;
        this.registration = registration;
        this.termSettings = termSettings;
    }

    @GetMapping
    public List<Map<String, Object>> search(@RequestParam(required = false) String search,
                                            @RequestParam(required = false) String department,
                                            @RequestParam(defaultValue = "false") boolean openOnly,
                                            @RequestAttribute(AuthSession.REQUEST_ATTRIBUTE) AuthSession session) {
        String q = search == null ? "" : search.trim().toLowerCase();
        boolean isStudent = session.role() == AuthSession.Role.STUDENT;
        List<Map<String, Object>> result = new ArrayList<>();

        for (Course c : courses.findByTermAndArchivedFalseOrderByCode(termSettings.getCurrentTerm())) {
            boolean matchesSearch = q.isEmpty()
                    || c.getCode().toLowerCase().contains(q)
                    || c.getTitle().toLowerCase().contains(q)
                    || (c.getInstructor() != null && c.getInstructor().toLowerCase().contains(q))
                    || (c.getDescription() != null && c.getDescription().toLowerCase().contains(q));
            boolean matchesDept = department == null || department.isBlank() || department.equalsIgnoreCase(c.getDepartment());
            if (!matchesSearch || !matchesDept || (openOnly && c.isFull())) continue;

            Map<String, Object> row = courseView(c);
            row.put("waitlistCount", waitlist.countByCourseCode(c.getCode()));
            if (isStudent) {
                String sid = session.userId();
                if (registration.isEnrolled(sid, c.getCode())) {
                    row.put("myStatus", "ENROLLED");
                } else {
                    waitlist.findByCourseCodeAndStudentId(c.getCode(), sid).ifPresent(w -> {
                        row.put("myStatus", "WAITLISTED");
                        row.put("myWaitlistPosition", w.getPosition());
                    });
                }
            }
            result.add(row);
        }
        return result;
    }

    @GetMapping("/departments")
    public List<String> departments() {
        return courses.findByTermAndArchivedFalseOrderByCode(termSettings.getCurrentTerm()).stream()
                .map(Course::getDepartment).filter(Objects::nonNull).distinct().sorted().toList();
    }

    static Map<String, Object> courseView(Course c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", c.getCode());
        m.put("title", c.getTitle());
        m.put("instructor", c.getInstructor());
        m.put("department", c.getDepartment());
        m.put("credits", c.getCredits());
        m.put("maxSeats", c.getMaxSeats());
        m.put("enrolledSeats", c.getEnrolledSeats());
        m.put("openSeats", c.getOpenSeats());
        m.put("status", c.getStatus());
        m.put("days", c.getDays());
        m.put("time", c.getTime());
        m.put("room", c.getRoom());
        m.put("term", c.getTerm());
        m.put("category", c.getCategory());
        m.put("description", c.getDescription());
        m.put("prerequisites", c.getPrerequisites());
        return m;
    }
}
