package com.university.sis.model;

import jakarta.persistence.*;
import java.util.List;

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
    private String status;
    private String days;
    private String time;
    private String room;
    private String description;
    private String term; // <-- Add this field

    @ElementCollection
    private List<String> prerequisites;

    // Getters and Setters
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDays() { return days; }
    public void setDays(String days) { this.days = days; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    // Add these two methods for term:
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }

    public List<String> getPrerequisites() { return prerequisites; }
    public void setPrerequisites(List<String> prerequisites) { this.prerequisites = prerequisites; }
}