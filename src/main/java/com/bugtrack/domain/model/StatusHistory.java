package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * One entry of a bug's audit trail: who moved the bug from one status to another, and why.
 */
@Entity
@Table(name = "status_history")
public class StatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Integer historyId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "bug_id", nullable = false)
    private Bug bug;

    @ManyToOne
    @JoinColumn(name = "changed_by")
    private User changedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status")
    private BugStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false)
    private BugStatus newStatus;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    /** Required by Hibernate. */
    protected StatusHistory() {
    }

    StatusHistory(Bug bug, User changedBy, BugStatus oldStatus, BugStatus newStatus, String reason) {
        if (newStatus == null) {
            throw new IllegalArgumentException("newStatus must not be null");
        }
        this.bug = bug;
        this.changedBy = changedBy;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason;
    }

    @PrePersist
    void onCreate() {
        if (changedAt == null) {
            changedAt = LocalDateTime.now();
        }
    }

    /** {@return the database id} */
    public Integer getHistoryId() {
        return historyId;
    }

    /** {@return the bug this entry belongs to} */
    public Bug getBug() {
        return bug;
    }

    /** {@return the user who made the change, or {@code null} for a system change} */
    public User getChangedBy() {
        return changedBy;
    }

    /** {@return the previous status, or {@code null} when the bug was created} */
    public BugStatus getOldStatus() {
        return oldStatus;
    }

    /** {@return the new status} */
    public BugStatus getNewStatus() {
        return newStatus;
    }

    /** {@return the reason given for the change, possibly {@code null}} */
    public String getReason() {
        return reason;
    }

    /** {@return when the change happened} */
    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}