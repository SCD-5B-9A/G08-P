package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.QueueStatus;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.repository.SyncQueueRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;

/**
 * Hibernate implementation of {@link SyncQueueRepository}.
 */
public class HibernateSyncQueueRepository extends HibernateRepositorySupport implements SyncQueueRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateSyncQueueRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public SyncQueueItem save(SyncQueueItem item) {
        return saveOrMerge(item, item.getQueueId());
    }

    @Override
    public List<SyncQueueItem> findPending(int linkId) {
        return session().createQuery(
                        "from SyncQueueItem q where q.link.linkId = :id and q.status = :status "
                                + "order by q.createdAt, q.queueId", SyncQueueItem.class)
                .setParameter("id", linkId)
                .setParameter("status", QueueStatus.PENDING)
                .getResultList();
    }
}