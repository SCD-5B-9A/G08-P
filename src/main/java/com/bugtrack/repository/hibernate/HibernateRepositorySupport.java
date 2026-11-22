package com.bugtrack.repository.hibernate;

import com.bugtrack.repository.TransactionManager;
import org.hibernate.Session;

/**
 * Shared helpers for the Hibernate repositories.
 */
abstract class HibernateRepositorySupport {

    private final TransactionManager transactions;

    HibernateRepositorySupport(TransactionManager transactions) {
        this.transactions = transactions;
    }

    /** The session of the running transaction. */
    protected Session session() {
        return transactions.currentSession();
    }

    /** Persists a new entity (no id yet) or merges a detached one. */
    protected <T> T saveOrMerge(T entity, Object id) {
        if (id == null) {
            session().persist(entity);
            return entity;
        }
        return session().merge(entity);
    }
}