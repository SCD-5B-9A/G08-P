package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.testsupport.SyncFixture;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GitHubSyncServiceTest {

    private SyncFixture f;
    private GitHubSyncService sync;
    private int pid;

    @BeforeEach
    void setUp() {
        f = new SyncFixture();
        f.publisher.subscribe(new SyncEventListener(f.tx, f.links, f.base.bugs, f.queue, f.logs));
        GitHubIssueImporter importer = new GitHubIssueImporter(f.tx, f.base.bugs, f.base.projects, f.logs,
                new BugFactory(f.labels), f.duplicates, f.publisher);
        GitHubChangePuller puller = new GitHubChangePuller(f.tx, f.gateway, f.base.bugs, f.logs, f.publisher);
        SyncQueueProcessor processor = new SyncQueueProcessor(f.tx, f.gateway, f.base.bugs, f.queue, f.logs,
                f.labels);
        sync = new GitHubSyncService(f.tx, f.linkService, f.gateway, f.links, f.queue, f.logs, f.base.bugs,
                importer, puller, processor);
        pid = f.project.getProjectId();
    }

    @AfterEach
    void tearDown() {
        f.close();
    }

    @Test
    void syncNowImportsIssuesSkipsPullRequestsAndStoresTheTime() {
        f.gateway.addIssue("First problem", "Details", List.of("bug"));
        f.gateway.addIssue("Second problem", "More", List.of());
        f.gateway.addPullRequest("A pull request");
        assertNull(f.currentLink().getLastSyncedAt());

        SyncResult result = sync.syncNow(f.admin, pid);

        assertEquals(2, result.imported());
        assertEquals(1, result.skippedPullRequests());
        assertNotNull(f.currentLink().getLastSyncedAt());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getMessage().contains("Poll finished")));
    }

    @Test
    void syncNowNeedsPermissionAndALink() {
        assertThrows(PermissionDeniedException.class, () -> sync.syncNow(f.tester, pid));
        assertThrows(PermissionDeniedException.class, () -> sync.syncNow(f.developer, pid));
        Project other = f.base.project("Other", f.admin);
        assertThrows(NotFoundException.class, () -> sync.syncNow(f.admin, other.getProjectId()));
    }

    @Test
    void aFailedReadKeepsTheSyncTimeUnsetAndIsLogged() {
        f.gateway.failNext(new GatewayException("GitHub is down", true));

        SyncResult result = sync.syncNow(f.admin, pid);

        assertEquals(1, result.failed());
        assertNull(f.currentLink().getLastSyncedAt());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getOutcome() == SyncOutcome.FAILED
                && entry.getMessage().contains("Could not read issues")));
    }

    @Test
    void localBugsArePushedFirstAndNeverImportedBack() {
        f.setAutoPush(true);
        Bug bug = f.reportLocalBug("Crash on save");

        SyncResult result = sync.syncNow(f.admin, pid);

        assertEquals(1, result.pushed());
        assertEquals(0, result.imported());
        assertEquals(1, f.tx.execute(() -> f.base.bugs.findByProject(pid)).size());
        assertEquals(1, f.reload(bug.getBugId()).getGithubIssueNumber());
    }

    @Test
    void ownCommentsDoNotComeBack() {
        f.setAutoPush(true);
        Bug bug = f.reportLocalBug("Crash on save");
        sync.syncNow(f.admin, pid);
        f.bugService.addComment(f.tester, bug.getBugId(), "Please retest");

        sync.syncNow(f.admin, pid);
        sync.syncNow(f.admin, pid);

        Bug reloaded = f.reload(bug.getBugId());
        assertEquals(1, reloaded.getComments().size());
        assertEquals(BugSource.LOCAL, reloaded.getComments().get(0).getSource());
        assertEquals(1, f.gateway.commentsOf(1).size());
    }

    @Test
    void gitHubCloseAndReopenMoveTheLinkedBug() {
        f.gateway.addIssue("Login crashes", "Details", List.of());
        sync.syncNow(f.admin, pid);
        assertEquals(BugStatus.NEW, f.bugForIssue(1).getStatus());

        f.gateway.closeIssue(1);
        SyncResult closed = sync.syncNow(f.admin, pid);
        assertEquals(1, closed.statusChanges());
        assertEquals(BugStatus.RESOLVED, f.bugForIssue(1).getStatus());

        f.gateway.reopenIssue(1);
        sync.syncNow(f.admin, pid);
        assertEquals(BugStatus.REOPENED, f.bugForIssue(1).getStatus());
    }

    @Test
    void managersCanPushOneBugManually() {
        Bug bug = f.reportLocalBug("Manual push");
        int id = bug.getBugId();
        assertThrows(PermissionDeniedException.class, () -> sync.pushBug(f.tester, id));

        sync.pushBug(f.admin, id);

        assertEquals(1, f.reload(id).getGithubIssueNumber());
        assertThrows(DuplicateException.class, () -> sync.pushBug(f.admin, id));
        assertThrows(NotFoundException.class, () -> sync.pushBug(f.admin, 9999));
    }

    @Test
    void retryNowPushesTheWaitingUpdatesAndTheLogIsReadable() {
        f.setAutoPush(true);
        f.reportLocalBug("Crash");
        f.gateway.failNext(new GatewayException("down", true));

        assertEquals(1, sync.retryNow(f.admin, pid).failed());
        assertEquals(1, sync.pendingQueue(f.admin, pid).size());
        assertEquals(1, sync.retryNow(f.admin, pid).pushed());
        assertTrue(sync.pendingQueue(f.admin, pid).isEmpty());
        assertFalse(sync.recentLog(f.admin, pid, 10).isEmpty());
        assertThrows(PermissionDeniedException.class, () -> sync.recentLog(f.tester, pid, 10));
    }

    @Test
    void theBackgroundRunSkipsDisabledAndUnlinkedProjects() {
        f.setSyncEnabled(false);
        f.gateway.addIssue("Ignored", "Details", List.of());
        Project other = f.base.project("Other", f.admin);

        assertTrue(sync.runSync(pid).isEmpty());
        assertTrue(sync.runSync(other.getProjectId()).isEmpty());
        assertTrue(sync.pendingQueue(f.admin, other.getProjectId()).isEmpty());
        assertEquals(0, f.gateway.calls().size());
    }
}