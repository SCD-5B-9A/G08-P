package com.bugtrack.repository;

import com.bugtrack.domain.model.Notification;
import java.util.List;

/**
 * Stores in-app notifications.
 */
public interface NotificationRepository {

    /**
     * Saves a notification.
     *
     * @param notification the notification to save
     * @return the saved notification
     */
    Notification save(Notification notification);

    /**
     * Lists the notifications of a user.
     *
     * @param userId the user id
     * @return the notifications, newest first
     */
    List<Notification> findForUser(int userId);

    /**
     * Counts the unread notifications of a user.
     *
     * @param userId the user id
     * @return the number of unread notifications
     */
    long countUnread(int userId);
}