package com.university.sis.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Computed (not stored) academic record built from a student's COMPLETED enrollments.
 * GPA = sum(grade points x credits) / sum(credits), over graded courses.
 */
public class Transcript {

    public record Line(String courseCode, String title, double credits, String grade) {}

    public record Term(String term, List<Line> courses, double termGpa) {}

    private final String studentId;
    private final String studentName;
    private final String program;
    private final List<Term> terms = new ArrayList<>();
    private double cumulativeGpa;
    private int totalEarnedCredits;
    private int inProgressCredits;

    public Transcript(String studentId, String studentName, String program) {
        this.studentId = studentId;
        this.studentName = studentName;
        this.program = program;
    }

    /** GPA over a list of graded lines, rounded to two decimals. */
    public static double calculateGpa(List<Line> lines) {
        double points = 0;
        double credits = 0;
        for (Line l : lines) {
            Enrollment e = new Enrollment();
            e.setGrade(l.grade());
            points += e.getGradePoints() * l.credits();
            credits += l.credits();
        }
        return credits == 0 ? 0.0 : Math.round(points / credits * 100.0) / 100.0;
    }

    public double calculateGpa() {
        List<Line> all = new ArrayList<>();
        terms.forEach(t -> all.addAll(t.courses()));
        return calculateGpa(all);
    }

    public String getStudentId() { return studentId; }
    public String getStudentName() { return studentName; }
    public String getProgram() { return program; }
    public List<Term> getTerms() { return terms; }
    public double getCumulativeGpa() { return cumulativeGpa; }
    public void setCumulativeGpa(double cumulativeGpa) { this.cumulativeGpa = cumulativeGpa; }
    public int getTotalEarnedCredits() { return totalEarnedCredits; }
    public void setTotalEarnedCredits(int totalEarnedCredits) { this.totalEarnedCredits = totalEarnedCredits; }
    public int getInProgressCredits() { return inProgressCredits; }
    public void setInProgressCredits(int inProgressCredits) { this.inProgressCredits = inProgressCredits; }
}
