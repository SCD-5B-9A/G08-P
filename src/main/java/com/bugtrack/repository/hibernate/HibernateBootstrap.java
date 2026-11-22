package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Notification;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Resolution;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.model.User;
import com.bugtrack.util.DbConfig;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

/**
 * Builds the Hibernate {@link SessionFactory} and knows which classes are entities.
 */
public final class HibernateBootstrap {

    private static final List<Class<?>> ENTITIES = List.of(
            User.class, Administrator.class, Developer.class, QATester.class, Project.class,
            GitHubLink.class, Bug.class, Comment.class, StatusHistory.class, Resolution.class,
            SyncQueueItem.class, SyncLog.class, Notification.class);

    private HibernateBootstrap() {
    }

    /**
     * Creates a configuration that already lists all entities. Callers add the connection
     * settings; tests use it with an in-memory database.
     *
     * @return a configuration without connection settings
     */
    public static Configuration configuration() {
        Configuration configuration = new Configuration();
        ENTITIES.forEach(configuration::addAnnotatedClass);
        return configuration;
    }

    /**
     * Builds a session factory for the MySQL database named in the local configuration.
     * The tables are not created or changed; they come from {@code db/schema.sql}.
     *
     * @param config the database settings
     * @return the session factory; close it when the application exits
     */
    public static SessionFactory build(DbConfig config) {
        return configuration()
                .setProperty("hibernate.connection.url", config.getUrl())
                .setProperty("hibernate.connection.username", config.getUser())
                .setProperty("hibernate.connection.password", config.getPassword())
                .setProperty("hibernate.connection.pool_size", "5")
                .setProperty("hibernate.hbm2ddl.auto", "none")
                .buildSessionFactory();
    }
}