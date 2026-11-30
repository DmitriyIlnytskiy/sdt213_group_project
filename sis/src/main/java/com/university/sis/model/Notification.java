package com.university.sis.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** A message shown on the student's dashboard, e.g. after an automatic waitlist promotion. */
@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String studentId;
    @Column(length = 1000)
    private String message;
    private LocalDateTime createdAt;
    private boolean readFlag;

    protected Notification() {}

    public Notification(String studentId, String message) {
        this.studentId = studentId;
        this.message = message;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getStudentId() { return studentId; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return readFlag; }
    public void markRead() { this.readFlag = true; }
}
