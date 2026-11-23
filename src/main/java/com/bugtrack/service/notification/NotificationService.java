package com.bugtrack.service.notification;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Notification;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.NotificationRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import java.util.List;

/**
 * Lets a user read their notifications, see how many are unread and mark them as read.
 */
public class NotificationService {

    private final TransactionManager transactions;
    private final NotificationRepository notifications;

    /**
     * Creates the service.
     *
     * @param transactions  the transaction manager
     * @param notifications the notification repository
     */
    public NotificationService(TransactionManager transactions, NotificationRepository notifications) {
        this.transactions = transactions;
        this.notifications = notifications;
    }

    /**
     * Lists the notifications of a user, newest first.
     *
     * @param user the user
     * @return the user's notifications
     */
    public List<Notification> listFor(User user) {
        Permissions.require(user, Action.VIEW_NOTIFICATIONS);
        return transactions.execute(() -> notifications.findForUser(user.getUserId()));
    }

    /**
     * Counts the unread notifications of a user.
     *
     * @param user the user
     * @return the number of unread notifications
     */
    public long unreadCount(User user) {
        Permissions.require(user, Action.VIEW_NOTIFICATIONS);
        return transactions.execute(() -> notifications.countUnread(user.getUserId()));
    }

    /**
     * Marks one of the user's notifications as read.
     *
     * @param user           the user
     * @param notificationId the notification
     * @throws NotFoundException if the user has no such notification
     */
    public void markRead(User user, int notificationId) {
        Permissions.require(user, Action.VIEW_NOTIFICATIONS);
        transactions.run(() -> notifications.findForUser(user.getUserId()).stream()
                .filter(n -> n.getNotificationId() == notificationId)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Notification not found: " + notificationId))
                .markRead());
    }
}