package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;

/**
 * Hibernate implementation of {@link SyncLogRepository}.
 */
public class HibernateSyncLogRepository extends HibernateRepositorySupport implements SyncLogRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateSyncLogRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public SyncLog save(SyncLog entry) {
        return saveOrMerge(entry, entry.getLogId());
    }

    @Override
    public List<SyncLog> findRecent(int linkId, int limit) {
        return session().createQuery(
                        "from SyncLog l where l.link.linkId = :id order by l.loggedAt desc, l.logId desc",
                        SyncLog.class)
                .setParameter("id", linkId)
                .setMaxResults(limit)
                .getResultList();
    }
}