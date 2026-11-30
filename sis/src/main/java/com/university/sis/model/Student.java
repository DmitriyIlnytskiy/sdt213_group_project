package com.university.sis.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

/**
 * A student user. GPA and earned credits are recalculated from the student's
 * Enrollment records (see TranscriptService) so they never drift from the transcript.
 */
@Entity
@Table(name = "students")
public class Student {
    @Id
    private String id;
    private String name;
    private String email;
    private String program;
    private String advisor;
    private double gpa;
    private int earnedCredits;
    private String academicStanding;

    @JsonIgnore
    private String passwordHash;

    public Student() {}

    public Student(String id, String name, String email, String program, String advisor, String academicStanding) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.program = program;
        this.advisor = advisor;
        this.academicStanding = academicStanding;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getProgram() { return program; }
    public void setProgram(String program) { this.program = program; }
    public String getAdvisor() { return advisor; }
    public void setAdvisor(String advisor) { this.advisor = advisor; }
    public double getGpa() { return gpa; }
    public void setGpa(double gpa) { this.gpa = gpa; }
    public int getEarnedCredits() { return earnedCredits; }
    public void setEarnedCredits(int earnedCredits) { this.earnedCredits = earnedCredits; }
    public String getAcademicStanding() { return academicStanding; }
    public void setAcademicStanding(String academicStanding) { this.academicStanding = academicStanding; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
