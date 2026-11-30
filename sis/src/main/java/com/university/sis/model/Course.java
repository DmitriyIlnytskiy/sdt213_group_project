package com.university.sis.model;

import jakarta.persistence.*;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A course offering in a given term. enrolledSeats is the live seat counter used by the
 * registration engine; status is derived from it rather than stored.
 */
@Entity
@Table(name = "courses")
public class Course {
    @Id
    private String code;
    private String title;
    private String instructor;
    private String department;
    private double credits;
    private int maxSeats;
    private int enrolledSeats;
    private String days;   // e.g. "Mon/Wed"
    private String time;   // e.g. "14:00-15:20"
    private String room;
    private String term;   // e.g. "Fall 2026"
    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    private CourseCategory category = CourseCategory.ELECTIVE;

    private boolean archived;

    @ElementCollection(fetch = FetchType.EAGER)
    private List<String> prerequisites = new ArrayList<>();

    public Course() {}

    /** True when every prerequisite is in the given set of passed course codes. */
    public boolean checkPrerequisites(Collection<String> completedCourses) {
        return missingPrerequisites(completedCourses).isEmpty();
    }

    public List<String> missingPrerequisites(Collection<String> completedCourses) {
        List<String> missing = new ArrayList<>();
        for (String p : prerequisites) {
            if (!completedCourses.contains(p)) missing.add(p);
        }
        return missing;
    }

    public boolean isFull() { return enrolledSeats >= maxSeats; }

    public int getOpenSeats() { return Math.max(0, maxSeats - enrolledSeats); }

    public void incrementEnrollment() {
        if (isFull()) throw new IllegalStateException("Course " + code + " is full");
        enrolledSeats++;
    }

    public void decrementEnrollment() {
        if (enrolledSeats > 0) enrolledSeats--;
    }

    public String getStatus() {
        if (archived) return "Archived";
        return isFull() ? "Full" : "Open";
    }

    /** True when both courses meet on a shared day and their time ranges overlap. */
    public boolean conflictsWith(Course other) {
        if (other == null || days == null || other.days == null || time == null || other.time == null) return false;
        Set<String> myDays = new HashSet<>(Arrays.asList(days.split("/")));
        boolean sharedDay = false;
        for (String d : other.days.split("/")) {
            if (myDays.contains(d)) { sharedDay = true; break; }
        }
        if (!sharedDay) return false;
        LocalTime[] a = parseTime(time);
        LocalTime[] b = parseTime(other.time);
        return a[0].isBefore(b[1]) && b[0].isBefore(a[1]);
    }

    private static LocalTime[] parseTime(String range) {
        String[] parts = range.split("-");
        return new LocalTime[] { LocalTime.parse(parts[0].trim()), LocalTime.parse(parts[1].trim()) };
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getInstructor() { return instructor; }
    public void setInstructor(String instructor) { this.instructor = instructor; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public double getCredits() { return credits; }
    public void setCredits(double credits) { this.credits = credits; }
    public int getMaxSeats() { return maxSeats; }
    public void setMaxSeats(int maxSeats) { this.maxSeats = maxSeats; }
    public int getEnrolledSeats() { return enrolledSeats; }
    public void setEnrolledSeats(int enrolledSeats) { this.enrolledSeats = enrolledSeats; }
    public String getDays() { return days; }
    public void setDays(String days) { this.days = days; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public CourseCategory getCategory() { return category; }
    public void setCategory(CourseCategory category) { this.category = category; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public List<String> getPrerequisites() { return prerequisites; }
    public void setPrerequisites(List<String> prerequisites) {
        this.prerequisites = prerequisites == null ? new ArrayList<>() : new ArrayList<>(prerequisites);
    }
}
