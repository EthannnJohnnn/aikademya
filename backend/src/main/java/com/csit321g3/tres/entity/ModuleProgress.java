package com.csit321g3.tres.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "module_progress")
public class ModuleProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "progress_id")
    private Integer progressId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private LearningModule module;

    // Nullable for existing databases; legacy links are not evidence of completion.
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private ProgressStatus status;

    @Column(name = "updated_at")
    private java.time.Instant updatedAt;

    public ProgressStatus getStatus() { return status == null ? ProgressStatus.NOT_STARTED : status; }
    public void setStatus(ProgressStatus status) { this.status = status; }
    public java.time.Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(java.time.Instant updatedAt) { this.updatedAt = updatedAt; }

    public ModuleProgress() {}

    public Integer getProgressId() {
        return progressId;
    }

    public void setProgressId(Integer progressId) {
        this.progressId = progressId;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LearningModule getModule() {
        return module;
    }

    public void setModule(LearningModule module) {
        this.module = module;
    }
}
