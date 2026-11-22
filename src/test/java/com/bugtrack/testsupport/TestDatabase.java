package com.bugtrack.testsupport;

import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.hibernate.HibernateBootstrap;
import java.util.UUID;
import org.hibernate.SessionFactory;

/**
 * A fresh in-memory H2 database with all tables created from the entity mappings. Create one
 * per test and close it afterwards.
 */
public final class TestDatabase implements AutoCloseable {

    private final SessionFactory sessionFactory;
    private final TransactionManager transactions;

    /** Boots a new, empty database. */
    public TestDatabase() {
        sessionFactory = HibernateBootstrap.configuration()
                .setProperty("hibernate.connection.driver_class", "org.h2.Driver")
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1")
                .setProperty("hibernate.connection.username", "sa")
                .setProperty("hibernate.connection.password", "")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .buildSessionFactory();
        transactions = new TransactionManager(sessionFactory);
    }

    /** {@return the transaction manager for this database} */
    public TransactionManager transactions() {
        return transactions;
    }

    /** {@return the session factory of this database} */
    public SessionFactory sessionFactory() {
        return sessionFactory;
    }

    @Override
    public void close() {
        sessionFactory.close();
    }
}