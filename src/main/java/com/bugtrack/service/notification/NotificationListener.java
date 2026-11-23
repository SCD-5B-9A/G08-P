package com.bugtrack.service.notification;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.Notification;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.domain.observer.BugEventListener;
import com.bugtrack.domain.observer.BugEventType;
import com.bugtrack.repository.NotificationRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Turns bug events into in-app notifications (FR-15). When a bug changes status or gets a
 * comment, its reporter and its assignee are told, except the person who made the change.
 * The notifications are saved inside the transaction of the change, so they exist only if the
 * change itself was saved.
 */
public class NotificationListener implements BugEventListener {

    private static final int MAX_MESSAGE_LENGTH = 280;

    private final NotificationRepository notifications;

    /**
     * Creates the listener.
     *
     * @param notifications where the notifications are saved
     */
    public NotificationListener(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Override
    public void onBugEvent(BugEvent event) {
        Bug bug = event.getBug();
        User actor = event.getActor();
        String message;
        if (event.getType() == BugEventType.STATUS_CHANGED) {
            message = "Bug #" + bug.getBugId() + " \"" + bug.getTitle() + "\": "
                    + event.getOldStatus() + " -> " + event.getNewStatus();
        } else if (event.getType() == BugEventType.COMMENT_ADDED) {
            Comment comment = event.getComment();
            if (actor == null && comment != null) {
                actor = comment.getAuthor();
            }
            message = "New comment on bug #" + bug.getBugId() + " \"" + bug.getTitle() + "\"";
        } else {
            return;
        }
        String text = message.length() > MAX_MESSAGE_LENGTH ? message.substring(0, MAX_MESSAGE_LENGTH) : message;

        Map<Integer, User> recipients = new LinkedHashMap<>();
        addRecipient(recipients, bug.getReporter(), actor);
        addRecipient(recipients, bug.getAssignee(), actor);
        for (User recipient : recipients.values()) {
            notifications.save(new Notification(recipient, bug, text));
        }
    }

    private static void addRecipient(Map<Integer, User> recipients, User candidate, User actor) {
        if (candidate == null || (actor != null && Objects.equals(candidate.getUserId(), actor.getUserId()))) {
            return;
        }
        recipients.putIfAbsent(candidate.getUserId(), candidate);
    }
}