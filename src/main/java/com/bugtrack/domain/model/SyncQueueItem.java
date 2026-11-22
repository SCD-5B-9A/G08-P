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
 * A GitHub update that failed and waits to be retried (FR-21). After too many failed
 * attempts the item is marked {@link QueueStatus#FAILED} and is no longer retried.
 */
@Entity
@Table(name = "sync_queue")
public class SyncQueueItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "queue_id")
    private Integer queueId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "link_id", nullable = false)
    private GitHubLink link;

    @ManyToOne(optional = false)
    @JoinColumn(name = "bug_id", nullable = false)
    private Bug bug;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private QueueStatus status = QueueStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    /** Required by Hibernate. */
    protected SyncQueueItem() {
    }

    /**
     * Creates a pending queue item.
     *
     * @param link    the GitHub link to use
     * @param bug     the bug the update is about
     * @param action  what to do, for example {@code UPDATE_STATUS}
     * @param payload extra data needed to repeat the update, may be {@code null}
     */
    public SyncQueueItem(GitHubLink link, Bug bug, String action, String payload) {
        if (link == null || bug == null || action == null || action.isBlank()) {
            throw new IllegalArgumentException("link, bug and action are required");
        }
        this.link = link;
        this.bug = bug;
        this.action = action;
        this.payload = payload;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /**
     * Records a failed attempt. The item stays pending until it has failed
     * {@code maxRetries} times, and is then marked failed for good.
     *
     * @param maxRetries how many failed attempts are allowed
     */
    public void recordFailure(int maxRetries) {
        retryCount++;
        lastAttemptAt = LocalDateTime.now();
        status = retryCount >= maxRetries ? QueueStatus.FAILED : QueueStatus.PENDING;
    }

    /** Records a successful attempt and marks the item done. */
    public void markDone() {
        lastAttemptAt = LocalDateTime.now();
        status = QueueStatus.DONE;
    }

    /** {@return the database id} */
    public Integer getQueueId() {
        return queueId;
    }

    /** {@return the GitHub link the update goes through} */
    public GitHubLink getLink() {
        return link;
    }

    /** {@return the bug the update is about} */
    public Bug getBug() {
        return bug;
    }

    /** {@return what to do} */
    public String getAction() {
        return action;
    }

    /** {@return the data needed to repeat the update, possibly {@code null}} */
    public String getPayload() {
        return payload;
    }

    /** {@return how many attempts have failed so far} */
    public int getRetryCount() {
        return retryCount;
    }

    /** {@return the queue state} */
    public QueueStatus getStatus() {
        return status;
    }

    /** {@return when the item was queued} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** {@return when the last attempt was made, or {@code null}} */
    public LocalDateTime getLastAttemptAt() {
        return lastAttemptAt;
    }
}