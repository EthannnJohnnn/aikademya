package com.csit321g3.tres.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(
    name = "uk_users_normalized_email", columnNames = "normalized_email"))
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Integer userId;

    @ManyToOne
    @JoinColumn(name = "school_id")
    private School school;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "full_name", length = 120)
    private String fullName;

    // Legacy rows can have a null key, including historical case-variant duplicates.
    @JsonIgnore
    @Column(name = "normalized_email")
    private String normalizedEmail;

    @PrePersist
    @PreUpdate
    private void updateEmailKey() {
        normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    // Existing users remain unable to sign in until a password is provisioned.
    @JsonIgnore
    @Column(name = "password_hash")
    private String passwordHash;

    @JsonIgnore
    public String getPasswordHash() { return passwordHash; }

    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public User() {}

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public School getSchool() {
        return school;
    }

    public void setSchool(School school) {
        this.school = school;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
}
