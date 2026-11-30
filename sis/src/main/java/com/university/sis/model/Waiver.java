package com.university.sis.model;

import jakarta.persistence.*;
import java.time.LocalDate;

/** An administrator's approval letting one student skip the prerequisite check for one course. */
@Entity
@Table(name = "waivers")
public class Waiver {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String studentId;
    private String courseCode;
    private String approvedByAdminId;
    private LocalDate grantedDate;
    private String reason;

    public Waiver() {}

    public Waiver(String studentId, String courseCode, String approvedByAdminId, String reason) {
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.approvedByAdminId = approvedByAdminId;
        this.reason = reason;
        this.grantedDate = LocalDate.now();
    }

    public boolean isValid() {
        return studentId != null && courseCode != null && approvedByAdminId != null && grantedDate != null;
    }

    public Long getId() { return id; }
    public String getStudentId() { return studentId; }
    public String getCourseCode() { return courseCode; }
    public String getApprovedByAdminId() { return approvedByAdminId; }
    public LocalDate getGrantedDate() { return grantedDate; }
    public String getReason() { return reason; }
}
