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
 * One line of the synchronization log: every import or push is recorded (FR-21).
 */
@Entity
@Table(name = "sync_log")
public class SyncLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Integer logId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "link_id", nullable = false)
    private GitHubLink link;

    @ManyToOne
    @JoinColumn(name = "bug_id")
    private Bug bug;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false)
    private SyncDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false)
    private SyncOutcome outcome;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "logged_at", nullable = false, updatable = false)
    private LocalDateTime loggedAt;

    /** Required by Hibernate. */
    protected SyncLog() {
    }

    /**
     * Creates a log entry.
     *
     * @param link      the GitHub link involved
     * @param bug       the bug involved, or {@code null} for a whole-repository step
     * @param direction whether this was an import or a push
     * @param outcome   how it ended
     * @param message   optional details, for example an error message
     */
    public SyncLog(GitHubLink link, Bug bug, SyncDirection direction, SyncOutcome outcome, String message) {
        if (link == null || direction == null || outcome == null) {
            throw new IllegalArgumentException("link, direction and outcome are required");
        }
        this.link = link;
        this.bug = bug;
        this.direction = direction;
        this.outcome = outcome;
        this.message = message;
    }

    @PrePersist
    void onCreate() {
        if (loggedAt == null) {
            loggedAt = LocalDateTime.now();
        }
    }

    /** {@return the database id} */
    public Integer getLogId() {
        return logId;
    }

    /** {@return the GitHub link involved} */
    public GitHubLink getLink() {
        return link;
    }

    /** {@return the bug involved, or {@code null}} */
    public Bug getBug() {
        return bug;
    }

    /** {@return import or push} */
    public SyncDirection getDirection() {
        return direction;
    }

    /** {@return how the step ended} */
    public SyncOutcome getOutcome() {
        return outcome;
    }

    /** {@return details, possibly {@code null}} */
    public String getMessage() {
        return message;
    }

    /** {@return when the entry was written} */
    public LocalDateTime getLoggedAt() {
        return loggedAt;
    }
}