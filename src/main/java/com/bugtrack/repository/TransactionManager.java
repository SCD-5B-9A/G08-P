package com.bugtrack.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

/**
 * Runs a unit of work in one database transaction. The session is bound to the current
 * thread, so every repository used inside the work joins the same transaction, and
 * Hibernate and JDBC code share it. If the work throws, everything is rolled back.
 *
 * <p>Calling {@link #execute(Supplier)} inside running work simply joins the outer
 * transaction; only the outermost call commits.
 */
public class TransactionManager {

    private static final Logger LOG = Logger.getLogger(TransactionManager.class.getName());

    private final SessionFactory sessionFactory;
    private final ThreadLocal<Session> current = new ThreadLocal<>();
    private final ThreadLocal<List<Runnable>> callbacks = new ThreadLocal<>();

    /**
     * Creates a transaction manager.
     *
     * @param sessionFactory the factory that opens database sessions
     */
    public TransactionManager(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    /**
     * Runs work that returns a value in a transaction. The transaction commits if the work
     * finishes and rolls back if it throws. Callbacks registered with
     * {@link #afterCommit(Runnable)} run after a successful commit.
     *
     * @param work the work to run
     * @param <T>  the type of the result
     * @return whatever the work returned
     */
    public <T> T execute(Supplier<T> work) {
        if (current.get() != null) {
            return work.get();
        }
        T result = null;
        List<Runnable> afterCommitCallbacks = List.of();
        Session session = sessionFactory.openSession();
        try {
            Transaction transaction = session.beginTransaction();
            current.set(session);
            callbacks.set(new ArrayList<>());
            try {
                result = work.get();
                transaction.commit();
            } catch (RuntimeException | Error e) {
                rollbackQuietly(transaction);
                throw e;
            }
            afterCommitCallbacks = callbacks.get();
        } finally {
            current.remove();
            callbacks.remove();
            session.close();
        }
        for (Runnable callback : afterCommitCallbacks) {
            try {
                callback.run();
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "After-commit callback failed", e);
            }
        }
        return result;
    }

    /**
     * Runs work that returns nothing in a transaction.
     *
     * @param work the work to run
     */
    public void run(Runnable work) {
        execute(() -> {
            work.run();
            return null;
        });
    }

    /**
     * Returns the session of the running transaction.
     *
     * @return the current session
     * @throws IllegalStateException if no transaction is running on this thread
     */
    public Session currentSession() {
        Session session = current.get();
        if (session == null) {
            throw new IllegalStateException(
                    "No transaction is running. Wrap the call in TransactionManager.run(...) or execute(...).");
        }
        return session;
    }

    /**
     * Registers something to run after the running transaction commits successfully. It is
     * dropped if the transaction rolls back, and a failure in it is logged and ignored.
     *
     * @param callback the work to run after the commit
     * @throws IllegalStateException if no transaction is running on this thread
     */
    public void afterCommit(Runnable callback) {
        currentSession();
        callbacks.get().add(callback);
    }

    private static void rollbackQuietly(Transaction transaction) {
        try {
            transaction.rollback();
        } catch (RuntimeException e) {
            LOG.log(Level.FINE, "Rollback failed", e);
        }
    }
}