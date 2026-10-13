package com.university.sis.model;

import jakarta.persistence.*;
import java.util.Set;

@Entity
@Table(name = "students")
public class Student {
    @Id
    private String id;
    private String name;
    private String program;
    private double gpa;
    private int earnedCredits;
    private String academicStanding;

    @ElementCollection
    private Set<String> completedCourses;

    @ElementCollection
    private Set<String> currentSchedule;

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getProgram() { return program; }
    public void setProgram(String program) { this.program = program; }
    public double getGpa() { return gpa; }
    public void setGpa(double gpa) { this.gpa = gpa; }
    public int getEarnedCredits() { return earnedCredits; }
    public void setEarnedCredits(int earnedCredits) { this.earnedCredits = earnedCredits; }
    public String getAcademicStanding() { return academicStanding; }
    public void setAcademicStanding(String academicStanding) { this.academicStanding = academicStanding; }
    public Set<String> getCompletedCourses() { return completedCourses; }
    public void setCompletedCourses(Set<String> completedCourses) { this.completedCourses = completedCourses; }
    public Set<String> getCurrentSchedule() { return currentSchedule; }
    public void setCurrentSchedule(Set<String> currentSchedule) { this.currentSchedule = currentSchedule; }
}