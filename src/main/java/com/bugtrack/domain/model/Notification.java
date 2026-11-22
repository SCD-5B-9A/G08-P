package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * An in-app notification for a user, for example "bug ready for QA" (optional feature FR-24).
 */
@Entity
@Table(name = "notifications")
public class Notification {

    /** Longest message that fits the database column. */
    public static final int MAX_MESSAGE_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Integer notificationId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne
    @JoinColumn(name = "bug_id")
    private Bug bug;

    @Column(name = "message", nullable = false, length = MAX_MESSAGE_LENGTH)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Required by Hibernate. */
    protected Notification() {
    }

    /**
     * Creates an unread notification. Messages longer than {@link #MAX_MESSAGE_LENGTH}
     * are cut to fit.
     *
     * @param user    the recipient
     * @param bug     the bug it is about, or {@code null}
     * @param message the text, not blank
     */
    public Notification(User user, Bug bug, String message) {
        if (user == null || message == null || message.isBlank()) {
            throw new IllegalArgumentException("user and message are required");
        }
        this.user = user;
        this.bug = bug;
        this.message = message.length() > MAX_MESSAGE_LENGTH
                ? message.substring(0, MAX_MESSAGE_LENGTH) : message;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /** Marks the notification as read. */
    public void markRead() {
        this.read = true;
    }

    /** {@return the database id} */
    public Integer getNotificationId() {
        return notificationId;
    }

    /** {@return the recipient} */
    public User getUser() {
        return user;
    }

    /** {@return the bug it is about, or {@code null}} */
    public Bug getBug() {
        return bug;
    }

    /** {@return the message text} */
    public String getMessage() {
        return message;
    }

    /** {@return whether the user has read it} */
    public boolean isRead() {
        return read;
    }

    /** {@return when the notification was created} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}