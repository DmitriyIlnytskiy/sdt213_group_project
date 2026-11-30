package com.university.sis.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One student's place in the FIFO waitlist of a full course. Position 1 is promoted first. */
@Entity
@Table(name = "waitlist_entries")
public class WaitlistEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String courseCode;
    private String studentId;
    private int position;
    private LocalDateTime addedTimestamp;

    public WaitlistEntry() {}

    public WaitlistEntry(String courseCode, String studentId, int position) {
        this.courseCode = courseCode;
        this.studentId = studentId;
        this.position = position;
        this.addedTimestamp = LocalDateTime.now();
    }

    public void updatePosition(int newPos) { this.position = newPos; }

    public Long getId() { return id; }
    public String getCourseCode() { return courseCode; }
    public String getStudentId() { return studentId; }
    public int getPosition() { return position; }
    public LocalDateTime getAddedTimestamp() { return addedTimestamp; }
}
