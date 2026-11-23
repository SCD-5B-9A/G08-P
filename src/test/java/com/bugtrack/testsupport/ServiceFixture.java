package com.bugtrack.testsupport;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.LoginRepository;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import com.bugtrack.repository.hibernate.HibernateBugRepository;
import com.bugtrack.repository.hibernate.HibernateProjectRepository;
import com.bugtrack.repository.hibernate.HibernateUserRepository;
import com.bugtrack.repository.jdbc.JdbcLoginRepository;
import com.bugtrack.util.PasswordHasher;

/**
 * An in-memory database with real repositories, for testing services. Create one per test and
 * close it afterwards.
 */
public final class ServiceFixture implements AutoCloseable {

    /** The database. */
    public final TestDatabase database = new TestDatabase();
    /** The transaction manager of the database. */
    public final TransactionManager tx = database.transactions();
    /** The user repository. */
    public final UserRepository users = new HibernateUserRepository(tx);
    /** The project repository. */
    public final ProjectRepository projects = new HibernateProjectRepository(tx);
    /** The bug repository. */
    public final BugRepository bugs = new HibernateBugRepository(tx);
    /** The login repository. */
    public final LoginRepository logins = new JdbcLoginRepository(tx);
    /** The password hasher. */
    public final PasswordHasher hasher = new PasswordHasher();

    /**
     * Saves a user directly, without going through a service.
     *
     * @param user the user to save
     * @return the saved user
     */
    public User save(User user) {
        return tx.execute(() -> users.save(user));
    }

    /**
     * Saves a bug directly, without going through a service.
     *
     * @param bug the bug to save
     * @return the saved bug
     */
    public Bug save(Bug bug) {
        return tx.execute(() -> bugs.save(bug));
    }

    /**
     * Saves an administrator with a placeholder password hash.
     *
     * @param username the login name, also used as the full name
     * @return the saved user
     */
    public User admin(String username) {
        return save(new Administrator(username, "hash", username, null));
    }

    /**
     * Saves a developer with a placeholder password hash.
     *
     * @param username the login name, also used as the full name
     * @return the saved user
     */
    public User developer(String username) {
        return save(new Developer(username, "hash", username, null));
    }

    /**
     * Saves a QA tester with a placeholder password hash.
     *
     * @param username the login name, also used as the full name
     * @return the saved user
     */
    public User tester(String username) {
        return save(new QATester(username, "hash", username, null));
    }

    /**
     * Saves a project.
     *
     * @param name    the project name
     * @param creator the user who creates it
     * @return the saved project
     */
    public Project project(String name, User creator) {
        return tx.execute(() -> projects.save(new Project(name, null, creator)));
    }

    @Override
    public void close() {
        database.close();
    }
}