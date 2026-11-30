package com.university.sis.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

/** An administrator account (registrar staff) with access to the admin console. */
@Entity
@Table(name = "admins")
public class Admin {
    @Id
    private String adminId;
    private String name;
    private String role;

    @JsonIgnore
    private String passwordHash;

    public Admin() {}

    public Admin(String adminId, String name, String role) {
        this.adminId = adminId;
        this.name = name;
        this.role = role;
    }

    public String getAdminId() { return adminId; }
    public String getName() { return name; }
    public String getRole() { return role; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
