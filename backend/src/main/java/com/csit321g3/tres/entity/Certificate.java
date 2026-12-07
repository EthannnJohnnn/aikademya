package com.csit321g3.tres.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "certificates",
    uniqueConstraints = {@UniqueConstraint(
        name = "uk_certificate_code",
        columnNames = "verification_code"
    ), @UniqueConstraint(name = "uk_certificate_user_module", columnNames = {"user_id", "award_module_id"})}
)
public class Certificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "certificate_id")
    private Integer certificateId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "verification_code", nullable = false)
    private String verificationCode;

    // Nullable additions retain legacy records without claiming they are module awards.
    // Scalar ID and snapshots survive catalog edits/deletions.
    @Column(name = "award_module_id", updatable = false)
    private Long awardModuleId;
    @Column(name = "recipient_name", length = 120, updatable = false)
    private String recipientName;
    @Column(name = "training_title", updatable = false)
    private String trainingTitle;
    @Column(name = "issued_at", updatable = false)
    private java.time.Instant issuedAt;

    public Long getAwardModuleId() { return awardModuleId; }
    public void setAwardModuleId(Long value) { awardModuleId = value; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String value) { recipientName = value; }
    public String getTrainingTitle() { return trainingTitle; }
    public void setTrainingTitle(String value) { trainingTitle = value; }
    public java.time.Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(java.time.Instant value) { issuedAt = value; }

    public Certificate() {}

    public Integer getCertificateId() { return certificateId; }
    public void setCertificateId(Integer certificateId) { this.certificateId = certificateId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getVerificationCode() { return verificationCode; }
    public void setVerificationCode(String verificationCode) { this.verificationCode = verificationCode; }
}
