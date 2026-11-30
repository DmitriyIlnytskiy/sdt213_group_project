package com.university.sis.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A restriction on a student account. Lifting a hold keeps the record (active = false)
 * so there is a history of who placed and lifted it.
 */
@Entity
@Table(name = "holds")
public class Hold {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String studentId;
    private String type; // Financial, Academic, Disciplinary
    private String details;
    private boolean active;
    private String placedBy;
    private LocalDateTime placedAt;
    private String liftedBy;
    private LocalDateTime liftedAt;

    public Hold() {}

    public Hold(String studentId, String type, String details) {
        this.studentId = studentId;
        this.type = type;
        this.details = details;
    }

    public void placeHold(String adminId) {
        this.active = true;
        this.placedBy = adminId;
        this.placedAt = LocalDateTime.now();
        this.liftedBy = null;
        this.liftedAt = null;
    }

    public void liftHold(String adminId) {
        this.active = false;
        this.liftedBy = adminId;
        this.liftedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getPlacedBy() { return placedBy; }
    public LocalDateTime getPlacedAt() { return placedAt; }
    public String getLiftedBy() { return liftedBy; }
    public LocalDateTime getLiftedAt() { return liftedAt; }
}
