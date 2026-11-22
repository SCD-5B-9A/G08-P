package com.bugtrack.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.PersistenceException;
import java.util.List;
import java.util.function.Consumer;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Saves and reloads every entity against an in-memory H2 database to prove that the
 * annotations, relationships, enums and the user inheritance are mapped correctly.
 */
class EntityMappingTest {

    private static SessionFactory sessionFactory;

    @BeforeAll
    static void createSessionFactory() {
        Configuration configuration = new Configuration()
                .setProperty("hibernate.connection.driver_class", "org.h2.Driver")
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:mapping;DB_CLOSE_DELAY=-1")
                .setProperty("hibernate.connection.username", "sa")
                .setProperty("hibernate.connection.password", "")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop");
        List<Class<?>> entities = List.of(User.class, Administrator.class, Developer.class,
                QATester.class, Project.class, GitHubLink.class, Bug.class, Comment.class,
                StatusHistory.class, Resolution.class, SyncQueueItem.class, SyncLog.class,
                Notification.class);
        entities.forEach(configuration::addAnnotatedClass);
        sessionFactory = configuration.buildSessionFactory();
    }

    @AfterAll
    static void closeSessionFactory() {
        sessionFactory.close();
    }

    private static void inTransaction(Consumer<Session> work) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                work.accept(session);
                transaction.commit();
            } catch (RuntimeException e) {
                try {
                    transaction.rollback();
                } catch (RuntimeException ignored) {
                    // the transaction was already rolled back
                }
                throw e;
            }
        }
    }

    @Test
    void usersComeBackAsTheirRoleSubclass() {
        int[] ids = new int[3];
        inTransaction(s -> {
            Administrator admin = new Administrator("map_admin", "hash", "Map Admin", null);
            Developer developer = new Developer("map_dev", "hash", "Map Dev", null);
            QATester tester = new QATester("map_qa", "hash", "Map QA", null);
            s.persist(admin);
            s.persist(developer);
            s.persist(tester);
            ids[0] = admin.getUserId();
            ids[1] = developer.getUserId();
            ids[2] = tester.getUserId();
        });
        inTransaction(s -> {
            assertInstanceOf(Administrator.class, s.get(User.class, ids[0]));
            assertInstanceOf(Developer.class, s.get(User.class, ids[1]));
            assertInstanceOf(QATester.class, s.get(User.class, ids[2]));
            User found = s.createQuery("from User u where u.username = :name", User.class)
                    .setParameter("name", "map_dev").getSingleResult();
            assertEquals(Role.DEVELOPER, found.getRole());
            assertNotNull(found.getCreatedAt());
            assertTrue(found.isActive());
        });
    }

    @Test
    void bugWithCommentsHistoryAndResolutionRoundTrips() {
        int[] ids = new int[1];
        inTransaction(s -> {
            Administrator admin = new Administrator("rt_admin", "hash", "RT Admin", null);
            Developer developer = new Developer("rt_dev", "hash", "RT Dev", null);
            QATester tester = new QATester("rt_qa", "hash", "RT QA", null);
            s.persist(admin);
            s.persist(developer);
            s.persist(tester);
            Project project = new Project("Round trip", "desc", admin);
            project.addMember(developer);
            s.persist(project);

            Bug bug = new Bug(project, tester, "Crash on save", "The app crashes", Severity.CRITICAL);
            bug.setPriority(Priority.HIGH);
            bug.setAssignee(developer);
            bug.setStepsToReproduce("1. Open 2. Save");
            bug.addComment(developer, "Looking into it");
            bug.recordStatusChange(tester, null, BugStatus.NEW, "Reported");
            bug.addResolution(developer, "Null pointer", "Added a null check", "SaveService");
            s.persist(bug);
            ids[0] = bug.getBugId();
        });
        inTransaction(s -> {
            Bug loaded = s.get(Bug.class, ids[0]);
            assertEquals("Crash on save", loaded.getTitle());
            assertEquals(Severity.CRITICAL, loaded.getSeverity());
            assertEquals(Priority.HIGH, loaded.getPriority());
            assertEquals(BugStatus.NEW, loaded.getStatus());
            assertEquals(BugSource.LOCAL, loaded.getSource());
            assertEquals("1. Open 2. Save", loaded.getStepsToReproduce());
            assertEquals("Round trip", loaded.getProject().getName());
            assertEquals("RT QA", loaded.getReporter().getFullName());
            assertEquals("RT Dev", loaded.getAssignee().getFullName());
            assertNotNull(loaded.getCreatedAt());
            assertNotNull(loaded.getUpdatedAt());
            assertTrue(loaded.isOpen());

            assertEquals(1, loaded.getComments().size());
            assertEquals("Looking into it", loaded.getComments().get(0).getBody());
            assertEquals(1, loaded.getStatusHistory().size());
            assertNull(loaded.getStatusHistory().get(0).getOldStatus());
            assertEquals(BugStatus.NEW, loaded.getStatusHistory().get(0).getNewStatus());
            assertEquals(1, loaded.getResolutions().size());
            assertEquals("SaveService", loaded.getResolutions().get(0).getAffectedComponents());

            assertEquals(1, loaded.getProject().getMembers().size());
        });
    }

    @Test
    void gitHubCommentsKeepTheirSourceAndAuthorName() {
        int[] ids = new int[1];
        inTransaction(s -> {
            Administrator admin = new Administrator("gc_admin", "hash", "GC Admin", null);
            s.persist(admin);
            Project project = new Project("GitHub comments", null, admin);
            s.persist(project);
            Bug bug = new Bug(project, admin, "From GitHub", "Imported", Severity.MINOR);
            bug.addGitHubComment("octocat", "Seen on GitHub", 42L);
            s.persist(bug);
            ids[0] = bug.getBugId();
        });
        inTransaction(s -> {
            Comment comment = s.get(Bug.class, ids[0]).getComments().get(0);
            assertEquals(BugSource.GITHUB, comment.getSource());
            assertEquals("octocat", comment.getAuthorDisplayName());
            assertEquals(42L, comment.getGithubCommentId());
            assertNull(comment.getAuthor());
        });
    }

    @Test
    void theSameGitHubIssueCannotBeSavedTwiceInOneProject() {
        Object[] project = new Object[2];
        inTransaction(s -> {
            Administrator admin = new Administrator("dup_admin", "hash", "Dup Admin", null);
            s.persist(admin);
            Project p = new Project("Duplicates", null, admin);
            s.persist(p);
            Bug first = new Bug(p, admin, "First", "Text", Severity.MINOR);
            first.linkToGitHubIssue(7, "https://github.com/o/r/issues/7");
            s.persist(first);
            project[0] = p;
            project[1] = admin;
        });
        assertThrows(PersistenceException.class, () -> inTransaction(s -> {
            Project p = s.get(Project.class, ((Project) project[0]).getProjectId());
            User admin = s.get(User.class, ((User) project[1]).getUserId());
            Bug second = new Bug(p, admin, "Second", "Text", Severity.MINOR);
            second.linkToGitHubIssue(7, "https://github.com/o/r/issues/7");
            s.persist(second);
        }));
    }

    @Test
    void aProjectCanHaveOnlyOneGitHubLink() {
        Object[] saved = new Object[1];
        inTransaction(s -> {
            Administrator admin = new Administrator("link_admin", "hash", "Link Admin", null);
            s.persist(admin);
            Project p = new Project("Linked", null, admin);
            s.persist(p);
            s.persist(new GitHubLink(p, "owner", "repo", "encrypted-token"));
            saved[0] = p;
        });
        inTransaction(s -> {
            Project p = s.get(Project.class, ((Project) saved[0]).getProjectId());
            GitHubLink link = s.createQuery("from GitHubLink l where l.project = :p", GitHubLink.class)
                    .setParameter("p", p).getSingleResult();
            assertEquals("encrypted-token", link.getTokenEncrypted());
            assertTrue(link.isSyncEnabled());
            assertFalse(link.isAutoPush());
        });
        assertThrows(PersistenceException.class, () -> inTransaction(s -> {
            Project p = s.get(Project.class, ((Project) saved[0]).getProjectId());
            s.persist(new GitHubLink(p, "owner", "other-repo", "another-token"));
        }));
    }

    @Test
    void syncQueueLogAndNotificationsAreSaved() {
        inTransaction(s -> {
            Administrator admin = new Administrator("sync_admin", "hash", "Sync Admin", null);
            s.persist(admin);
            Project project = new Project("Sync", null, admin);
            s.persist(project);
            Bug bug = new Bug(project, admin, "Sync bug", "Text", Severity.MINOR);
            s.persist(bug);
            GitHubLink link = new GitHubLink(project, "owner", "repo", "enc");
            s.persist(link);

            s.persist(new SyncQueueItem(link, bug, "UPDATE_STATUS", "{\"state\":\"closed\"}"));
            s.persist(new SyncLog(link, bug, SyncDirection.PUSH, SyncOutcome.QUEUED, "GitHub unreachable"));
            s.persist(new Notification(admin, bug, "Bug is ready for QA"));
        });
        inTransaction(s -> {
            Long pending = s.createQuery(
                            "select count(q) from SyncQueueItem q where q.status = :status", Long.class)
                    .setParameter("status", QueueStatus.PENDING).getSingleResult();
            assertEquals(1L, pending);

            SyncLog log = s.createQuery("from SyncLog", SyncLog.class).getSingleResult();
            assertEquals(SyncOutcome.QUEUED, log.getOutcome());
            assertEquals("GitHub unreachable", log.getMessage());
            assertNotNull(log.getLoggedAt());

            Notification notification = s.createQuery("from Notification", Notification.class)
                    .getSingleResult();
            assertFalse(notification.isRead());
            assertEquals("Bug is ready for QA", notification.getMessage());
        });
    }
}