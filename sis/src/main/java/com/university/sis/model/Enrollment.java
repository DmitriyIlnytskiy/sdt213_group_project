package com.university.sis.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Links a student to a course in a term. ENROLLED = current schedule, COMPLETED = graded
 * history used by the transcript, DROPPED = kept for the record.
 */
@Entity
@Table(name = "enrollments")
public class Enrollment {
    private static final Map<String, Double> GRADE_POINTS = Map.ofEntries(
            Map.entry("A", 4.0), Map.entry("A-", 3.7),
            Map.entry("B+", 3.3), Map.entry("B", 3.0), Map.entry("B-", 2.7),
            Map.entry("C+", 2.3), Map.entry("C", 2.0), Map.entry("C-", 1.7),
            Map.entry("D+", 1.3), Map.entry("D", 1.0), Map.entry("F", 0.0));

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String studentId;
    private String courseCode;

    @Enumerated(EnumType.STRING)
    private EnrollmentStatus status;
    private String term;
    private String grade;
    private LocalDateTime registeredAt;

    public Enrollment() {}

    public Enrollment(String studentId, String courseCode, String term, EnrollmentStatus status, String grade) {
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.term = term;
        this.status = status;
        this.grade = grade;
        this.registeredAt = LocalDateTime.now();
    }

    public static boolean isValidGrade(String grade) {
        return grade != null && GRADE_POINTS.containsKey(grade);
    }

    public double getGradePoints() {
        return grade == null ? 0.0 : GRADE_POINTS.getOrDefault(grade, 0.0);
    }

    /** A completed course with a grade of D or better counts as passed for prerequisites and credits. */
    public boolean isPassed() {
        return status == EnrollmentStatus.COMPLETED && grade != null && getGradePoints() >= 1.0;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }
    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public LocalDateTime getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(LocalDateTime registeredAt) { this.registeredAt = registeredAt; }
}
