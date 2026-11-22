package com.bugtrack.domain.observer;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.User;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Something that happened to a bug. The {@linkplain #getOrigin() origin} tells listeners where
 * the change came from, so that a change that arrived from GitHub is never pushed back to GitHub.
 */
public final class BugEvent {

    private final BugEventType type;
    private final Bug bug;
    private final BugStatus oldStatus;
    private final BugStatus newStatus;
    private final User actor;
    private final BugSource origin;
    private final Comment comment;
    private final LocalDateTime occurredAt = LocalDateTime.now();

    private BugEvent(BugEventType type, Bug bug, BugStatus oldStatus, BugStatus newStatus,
                     User actor, BugSource origin, Comment comment) {
        this.type = type;
        this.bug = Objects.requireNonNull(bug, "bug");
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.actor = actor;
        this.origin = Objects.requireNonNull(origin, "origin");
        this.comment = comment;
    }

    /**
     * Describes a newly created bug.
     *
     * @param bug    the new bug
     * @param actor  the user who created it, or {@code null} for an import
     * @param origin where the bug came from
     * @return the event
     */
    public static BugEvent created(Bug bug, User actor, BugSource origin) {
        return new BugEvent(BugEventType.CREATED, bug, null, BugStatus.NEW, actor, origin, null);
    }

    /**
     * Describes a status change, taking the details from its audit-trail entry.
     *
     * @param bug    the bug that changed
     * @param change the audit-trail entry of the change
     * @param origin where the change came from
     * @return the event
     */
    public static BugEvent statusChanged(Bug bug, StatusHistory change, BugSource origin) {
        return new BugEvent(BugEventType.STATUS_CHANGED, bug, change.getOldStatus(),
                change.getNewStatus(), change.getChangedBy(), origin, null);
    }

    /**
     * Describes a new comment. The origin is where the comment was written.
     *
     * @param bug     the bug that was commented on
     * @param comment the new comment
     * @return the event
     */
    public static BugEvent commentAdded(Bug bug, Comment comment) {
        return new BugEvent(BugEventType.COMMENT_ADDED, bug, null, null,
                comment.getAuthor(), comment.getSource(), comment);
    }

    /** {@return what kind of event this is} */
    public BugEventType getType() {
        return type;
    }

    /** {@return the bug the event is about} */
    public Bug getBug() {
        return bug;
    }

    /** {@return the previous status, or {@code null} if not a status change} */
    public BugStatus getOldStatus() {
        return oldStatus;
    }

    /** {@return the new status, or {@code null} for a comment event} */
    public BugStatus getNewStatus() {
        return newStatus;
    }

    /** {@return the user behind the event, or {@code null} for GitHub or system events} */
    public User getActor() {
        return actor;
    }

    /** {@return where the change came from, {@code LOCAL} for BugTrack or {@code GITHUB}} */
    public BugSource getOrigin() {
        return origin;
    }

    /** {@return the new comment, or {@code null} if not a comment event} */
    public Comment getComment() {
        return comment;
    }

    /** {@return when the event object was created} */
    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}