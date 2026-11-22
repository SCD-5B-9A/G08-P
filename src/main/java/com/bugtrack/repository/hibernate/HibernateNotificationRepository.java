package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.Notification;
import com.bugtrack.repository.NotificationRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;

/**
 * Hibernate implementation of {@link NotificationRepository}.
 */
public class HibernateNotificationRepository extends HibernateRepositorySupport
        implements NotificationRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateNotificationRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public Notification save(Notification notification) {
        return saveOrMerge(notification, notification.getNotificationId());
    }

    @Override
    public List<Notification> findForUser(int userId) {
        return session().createQuery(
                        "from Notification n where n.user.userId = :id order by n.createdAt desc, n.notificationId desc",
                        Notification.class)
                .setParameter("id", userId)
                .getResultList();
    }

    @Override
    public long countUnread(int userId) {
        return session().createQuery(
                        "select count(n) from Notification n where n.user.userId = :id and n.read = false",
                        Long.class)
                .setParameter("id", userId)
                .getSingleResult();
    }
}