package com.bugtrack.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Notification;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.SyncDirection;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.hibernate.HibernateBugRepository;
import com.bugtrack.repository.hibernate.HibernateGitHubLinkRepository;
import com.bugtrack.repository.hibernate.HibernateNotificationRepository;
import com.bugtrack.repository.hibernate.HibernateProjectRepository;
import com.bugtrack.repository.hibernate.HibernateSyncLogRepository;
import com.bugtrack.repository.hibernate.HibernateSyncQueueRepository;
import com.bugtrack.repository.hibernate.HibernateUserRepository;
import com.bugtrack.testsupport.TestDatabase;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HibernateRepositoriesTest {

    private TestDatabase database;
    private TransactionManager tx;
    private UserRepository users;
    private ProjectRepository projects;
    private BugRepository bugs;
    private GitHubLinkRepository links;
    private SyncQueueRepository queue;
    private SyncLogRepository logs;
    private NotificationRepository notifications;

    private User admin;
    private User developer;
    private User tester;
    private Project project;

    @BeforeEach
    void setUp() {
        database = new TestDatabase();
        tx = database.transactions();
        users = new HibernateUserRepository(tx);
        projects = new HibernateProjectRepository(tx);
        bugs = new HibernateBugRepository(tx);
        links = new HibernateGitHubLinkRepository(tx);
        queue = new HibernateSyncQueueRepository(tx);
        logs = new HibernateSyncLogRepository(tx);
        notifications = new HibernateNotificationRepository(tx);

        tx.run(() -> {
            admin = users.save(new Administrator("admin", "hash", "Admin User", null));
            developer = users.save(new Developer("dev", "hash", "Dev User", null));
            tester = users.save(new QATester("qa", "hash", "QA User", null));
            project = projects.save(new Project("BugTrack", "Demo", admin));
        });
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    private Bug newBug(String title) {
        return new Bug(project, tester, title, "Description", Severity.MAJOR);
    }

    private void closeThroughLifecycle(Bug bug) {
        bug.assignTo(developer, admin);
        bug.changeStatus(BugStatus.IN_PROGRESS, developer, null);
        bug.addResolution(developer, "Root cause", "Fix", null);
        bug.changeStatus(BugStatus.RESOLVED, developer, null);
        bug.changeStatus(BugStatus.VERIFIED, tester, null);
        bug.changeStatus(BugStatus.CLOSED, tester, null);
    }

    private static List<String> usernames(List<User> list) {
        return list.stream().map(User::getUsername).collect(Collectors.toList());
    }

    private static List<String> titles(List<Bug> list) {
        return list.stream().map(Bug::getTitle).collect(Collectors.toList());
    }

    private static List<String> names(List<Project> list) {
        return list.stream().map(Project::getName).collect(Collectors.toList());
    }

    @Test
    void usersCanBeFoundByIdUsernameAndRole() {
        tx.run(() -> {
            assertEquals("Dev User", users.findById(developer.getUserId()).orElseThrow().getFullName());
            assertTrue(users.findByUsername("qa").isPresent());
            assertTrue(users.findByUsername("nobody").isEmpty());
            assertTrue(users.existsByUsername("admin"));
            assertFalse(users.existsByUsername("nobody"));
            assertEquals(List.of("dev"), usernames(users.findByRole(Role.DEVELOPER)));
            assertEquals(3, users.findAll().size());
        });
    }

    @Test
    void aDetachedUserCanBeUpdated() {
        User saved = tx.execute(() -> users.save(new Developer("dev2", "hash", "Second Dev", null)));
        saved.setFullName("Renamed Dev");
        tx.run(() -> users.save(saved));
        tx.run(() -> assertEquals("Renamed Dev", users.findByUsername("dev2").orElseThrow().getFullName()));
    }

    @Test
    void projectsCanBeFoundByNameAndTeam() {
        Project archived = new Project("Old", null, admin);
        archived.archive();
        tx.run(() -> {
            projects.findById(project.getProjectId()).orElseThrow()
                    .addMember(users.findById(developer.getUserId()).orElseThrow());
            projects.save(archived);
        });
        tx.run(() -> {
            assertEquals("BugTrack", projects.findByName("BugTrack").orElseThrow().getName());
            assertEquals(2, projects.findAll().size());
            assertEquals(List.of("BugTrack"), names(projects.findActive()));
            assertEquals(List.of("dev"), usernames(projects.findMembers(project.getProjectId())));
            assertEquals(List.of("BugTrack"), names(projects.findForUser(developer.getUserId())));
            assertTrue(projects.findForUser(tester.getUserId()).isEmpty());
        });
    }

    @Test
    void bugsAreFoundByProjectAssigneeAndOpenState() {
        Bug first = newBug("First");
        Bug second = newBug("Second");
        second.assignTo(developer, admin);
        Bug closed = newBug("Closed");
        closeThroughLifecycle(closed);
        tx.run(() -> {
            bugs.save(first);
            bugs.save(second);
            bugs.save(closed);
        });
        tx.run(() -> {
            int projectId = project.getProjectId();
            assertEquals(List.of("Closed", "Second", "First"), titles(bugs.findByProject(projectId)));
            assertEquals(List.of("Second", "First"), titles(bugs.findOpenByProject(projectId)));
            assertEquals(List.of("Closed", "Second"), titles(bugs.findByAssignee(developer.getUserId())));
        });
    }

    @Test
    void bugsLinkedToGitHubCanBeFound() {
        Bug linked = newBug("Linked");
        linked.linkToGitHubIssue(7, "https://github.com/o/r/issues/7");
        tx.run(() -> {
            bugs.save(linked);
            bugs.save(newBug("Local only"));
        });
        tx.run(() -> {
            int projectId = project.getProjectId();
            assertEquals("Linked", bugs.findByGitHubIssue(projectId, 7).orElseThrow().getTitle());
            assertTrue(bugs.findByGitHubIssue(projectId, 8).isEmpty());
            assertEquals(List.of("Linked"), titles(bugs.findLinkedToGitHub(projectId)));
        });
    }

    @Test
    void bugDetailsStayReadableAfterTheTransactionEnds() {
        Bug bug = newBug("Detailed");
        bug.addComment(developer, "Looking into it");
        bug.addGitHubComment("octocat", "Seen on GitHub", 42L);
        bug.recordStatusChange(tester, null, BugStatus.NEW, "Reported");
        bug.addResolution(developer, "Root cause", "Fix", null);
        Integer id = tx.execute(() -> bugs.save(bug).getBugId());

        Bug loaded = tx.execute(() -> bugs.findByIdWithDetails(id).orElseThrow());

        assertEquals(2, loaded.getComments().size());
        assertEquals(1, loaded.getStatusHistory().size());
        assertEquals(1, loaded.getResolutions().size());
        tx.run(() -> {
            assertTrue(bugs.hasGitHubComment(id, 42L));
            assertFalse(bugs.hasGitHubComment(id, 43L));
        });
    }

    @Test
    void gitHubLinksAreFoundByProjectAndOnlyEnabledOnesAreSynced() {
        tx.run(() -> {
            Project second = projects.save(new Project("Second", null, admin));
            links.save(new GitHubLink(project, "o", "r1", "enc"));
            GitHubLink disabled = new GitHubLink(second, "o", "r2", "enc");
            disabled.setSyncEnabled(false);
            links.save(disabled);
        });
        tx.run(() -> {
            assertEquals("r1", links.findByProject(project.getProjectId()).orElseThrow().getRepoName());
            assertEquals(1, links.findAllSyncEnabled().size());
        });
    }

    @Test
    void aLinkCanBeDeleted() {
        GitHubLink link = tx.execute(() -> links.save(new GitHubLink(project, "o", "r", "enc")));
        tx.run(() -> links.delete(link));
        tx.run(() -> assertTrue(links.findByProject(project.getProjectId()).isEmpty()));
    }

    @Test
    void syncQueueLogAndNotificationsCanBeStoredAndQueried() {
        Bug savedBug = tx.execute(() -> bugs.save(newBug("Sync bug")));
        GitHubLink savedLink = tx.execute(() -> links.save(new GitHubLink(project, "o", "r", "enc")));
        int linkId = savedLink.getLinkId();
        int developerId = developer.getUserId();
        tx.run(() -> {
            queue.save(new SyncQueueItem(savedLink, savedBug, "UPDATE_STATUS", "{}"));
            queue.save(new SyncQueueItem(savedLink, savedBug, "ADD_COMMENT", "hi"));
            logs.save(new SyncLog(savedLink, savedBug, SyncDirection.PUSH, SyncOutcome.QUEUED, "first"));
            logs.save(new SyncLog(savedLink, savedBug, SyncDirection.PUSH, SyncOutcome.SUCCESS, "second"));
            notifications.save(new Notification(developer, savedBug, "Assigned to you"));
            notifications.save(new Notification(developer, savedBug, "Reopened"));
        });
        tx.run(() -> {
            List<SyncQueueItem> pending = queue.findPending(linkId);
            assertEquals(List.of("UPDATE_STATUS", "ADD_COMMENT"),
                    pending.stream().map(SyncQueueItem::getAction).collect(Collectors.toList()));
            pending.get(0).markDone();
        });
        tx.run(() -> {
            assertEquals(1, queue.findPending(linkId).size());
            List<SyncLog> recent = logs.findRecent(linkId, 1);
            assertEquals(1, recent.size());
            assertEquals("second", recent.get(0).getMessage());
            assertEquals(2L, notifications.countUnread(developerId));
            notifications.findForUser(developerId).get(0).markRead();
        });
        tx.run(() -> assertEquals(1L, notifications.countUnread(developerId)));
    }

    @Test
    void aUsersRoleCanBeChanged() {
        tx.run(() -> users.changeRole(developer.getUserId(), Role.QA));
        tx.run(() -> {
            User changed = users.findById(developer.getUserId()).orElseThrow();
            assertEquals(Role.QA, changed.getRole());
            assertInstanceOf(QATester.class, changed);
        });
    }
}