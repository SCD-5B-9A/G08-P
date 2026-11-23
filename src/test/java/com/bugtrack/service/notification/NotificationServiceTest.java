package com.bugtrack.service.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.domain.strategy.DefaultLabelMapping;
import com.bugtrack.domain.strategy.TitleSimilarityStrategy;
import com.bugtrack.repository.NotificationRepository;
import com.bugtrack.repository.hibernate.HibernateNotificationRepository;
import com.bugtrack.repository.jdbc.JdbcBugSearchRepository;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.bug.BugService;
import com.bugtrack.testsupport.ServiceFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    private ServiceFixture fixture;
    private BugService bugs;
    private NotificationService notifications;
    private User admin;
    private User developer;
    private User reporter;
    private Bug bug;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        NotificationRepository repository = new HibernateNotificationRepository(fixture.tx);
        BugEventPublisher publisher = new BugEventPublisher();
        publisher.subscribe(new NotificationListener(repository));
        bugs = new BugService(fixture.tx, fixture.bugs, new JdbcBugSearchRepository(fixture.tx),
                fixture.projects, fixture.users, new BugFactory(new DefaultLabelMapping()),
                new TitleSimilarityStrategy(), publisher);
        notifications = new NotificationService(fixture.tx, repository);

        admin = fixture.admin("admin");
        developer = fixture.developer("dev");
        reporter = fixture.tester("qa");
        Project project = fixture.project("BugTrack", admin);
        bug = bugs.reportBug(reporter, project.getProjectId(), "Login crashes", "Details",
                null, null, null, Severity.MAJOR);
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    @Test
    void reportingABugNotifiesNobody() {
        assertEquals(0, notifications.unreadCount(reporter));
        assertEquals(0, notifications.unreadCount(developer));
    }

    @Test
    void theReporterAndTheAssigneeAreToldAboutChangesExceptTheirOwn() {
        int id = bug.getBugId();

        bugs.assignBug(admin, id, developer.getUserId());
        assertEquals(1, notifications.unreadCount(reporter));
        assertEquals(1, notifications.unreadCount(developer));

        bugs.startWork(developer, id);
        assertEquals(2, notifications.unreadCount(reporter));
        assertEquals(1, notifications.unreadCount(developer));

        bugs.addComment(developer, id, "Looking into it");
        assertEquals(3, notifications.unreadCount(reporter));
        assertEquals(1, notifications.unreadCount(developer));
        assertTrue(notifications.listFor(developer).get(0).getMessage().contains("ASSIGNED"));
    }

    @Test
    void notificationsCanBeMarkedAsRead() {
        bugs.assignBug(admin, bug.getBugId(), developer.getUserId());
        int notificationId = notifications.listFor(developer).get(0).getNotificationId();

        notifications.markRead(developer, notificationId);

        assertEquals(0, notifications.unreadCount(developer));
        assertEquals(1, notifications.listFor(developer).size());
    }

    @Test
    void usersCannotMarkTheNotificationsOfOthers() {
        bugs.assignBug(admin, bug.getBugId(), developer.getUserId());
        int notificationId = notifications.listFor(developer).get(0).getNotificationId();

        assertThrows(NotFoundException.class, () -> notifications.markRead(reporter, notificationId));
        assertThrows(NotFoundException.class, () -> notifications.markRead(developer, 9999));
        assertEquals(1, notifications.unreadCount(developer));
    }
}