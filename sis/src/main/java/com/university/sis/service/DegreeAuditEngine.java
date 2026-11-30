package com.university.sis.service;

import com.university.sis.model.*;
import com.university.sis.repository.CourseRepository;
import com.university.sis.repository.EnrollmentRepository;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Checks a student's credits against the 120-credit degree template
 * (Core 60, Electives 34, Gen Ed 26).
 */
@Service
public class DegreeAuditEngine {

    public static final Map<CourseCategory, Integer> REQUIRED = new EnumMap<>(Map.of(
            CourseCategory.CORE, 60,
            CourseCategory.ELECTIVE, 34,
            CourseCategory.GEN_ED, 26));
    public static final int TOTAL_REQUIRED = 120;

    public record Row(String requirement, int required, int completed, int inProgress, int remaining) {}

    public record DegreeProgress(List<Row> rows, int totalRequired, int totalCompleted, int totalInProgress, int totalRemaining) {}

    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;

    public DegreeAuditEngine(EnrollmentRepository enrollments, CourseRepository courses) {
        this.enrollments = enrollments;
        this.courses = courses;
    }

    public DegreeProgress evaluateProgress(String studentId) {
        Map<CourseCategory, Integer> completed = new EnumMap<>(CourseCategory.class);
        Map<CourseCategory, Integer> inProgress = new EnumMap<>(CourseCategory.class);

        for (Enrollment e : enrollments.findByStudentId(studentId)) {
            Course c = courses.findById(e.getCourseCode()).orElse(null);
            if (c == null) continue;
            int credits = (int) Math.round(c.getCredits());
            if (e.isPassed()) completed.merge(c.getCategory(), credits, Integer::sum);
            else if (e.getStatus() == EnrollmentStatus.ENROLLED) inProgress.merge(c.getCategory(), credits, Integer::sum);
        }

        List<Row> rows = new ArrayList<>();
        int totalCompleted = 0, totalInProgress = 0;
        for (CourseCategory cat : CourseCategory.values()) {
            int req = REQUIRED.get(cat);
            int done = completed.getOrDefault(cat, 0);
            int prog = inProgress.getOrDefault(cat, 0);
            rows.add(new Row(label(cat), req, done, prog, Math.max(0, req - done - prog)));
            totalCompleted += done;
            totalInProgress += prog;
        }
        int totalRemaining = Math.max(0, TOTAL_REQUIRED - totalCompleted - totalInProgress);
        return new DegreeProgress(rows, TOTAL_REQUIRED, totalCompleted, totalInProgress, totalRemaining);
    }

    public int getRemainingCredits(String studentId) {
        return evaluateProgress(studentId).totalRemaining();
    }

    private static String label(CourseCategory c) {
        return switch (c) {
            case CORE -> "Core";
            case ELECTIVE -> "Electives";
            case GEN_ED -> "Gen Ed";
        };
    }
}
