package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.testsupport.SyncFixture;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GitHubChangePullerTest {

    private SyncFixture f;
    private GitHubIssueImporter importer;
    private GitHubChangePuller puller;

    @BeforeEach
    void setUp() {
        f = new SyncFixture();
        importer = new GitHubIssueImporter(f.tx, f.base.bugs, f.base.projects, f.logs,
                new BugFactory(f.labels), f.duplicates, f.publisher);
        puller = new GitHubChangePuller(f.tx, f.gateway, f.base.bugs, f.logs, f.publisher);
        f.gateway.addIssue("Login crashes", "Details", List.of());
        importer.importNew(f.link, f.gateway.listIssues(f.ref, null));
    }

    @AfterEach
    void tearDown() {
        f.close();
    }

    private SyncResult pull() {
        return puller.pull(f.link, f.ref, f.gateway.listIssues(f.ref, null), null);
    }

    private void resolveLocally() {
        f.tx.run(() -> {
            Bug bug = f.base.bugs.findByGitHubIssue(f.project.getProjectId(), 1).orElseThrow();
            bug.changeStatusFromGitHub(BugStatus.RESOLVED, "fixed locally");
            f.base.bugs.save(bug);
        });
    }

    @Test
    void aClosedIssueMovesTheBugToResolvedNeverToClosed() {
        f.gateway.closeIssue(1);

        SyncResult result = pull();

        assertEquals(1, result.statusChanges());
        Bug bug = f.bugForIssue(1);
        assertEquals(BugStatus.RESOLVED, bug.getStatus());
        assertFalse(bug.getGithubIssueOpen());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getMessage().contains("closed on GitHub")));
    }

    @Test
    void pullingAgainChangesNothing() {
        f.gateway.closeIssue(1);
        pull();

        SyncResult again = pull();

        assertEquals(0, again.statusChanges());
        assertEquals(BugStatus.RESOLVED, f.bugForIssue(1).getStatus());
    }

    @Test
    void reopeningTheIssueReopensTheBug() {
        f.gateway.closeIssue(1);
        pull();
        f.gateway.reopenIssue(1);

        SyncResult result = pull();

        assertEquals(1, result.statusChanges());
        Bug bug = f.bugForIssue(1);
        assertEquals(BugStatus.REOPENED, bug.getStatus());
        assertTrue(bug.getGithubIssueOpen());
    }

    @Test
    void anOpenIssueDoesNotReopenABugThatBugTrackResolved() {
        resolveLocally();

        SyncResult result = pull();

        assertEquals(0, result.statusChanges());
        assertEquals(BugStatus.RESOLVED, f.bugForIssue(1).getStatus());
    }

    @Test
    void closingTheIssueOfAnAlreadyResolvedBugChangesNothing() {
        resolveLocally();
        f.gateway.closeIssue(1);

        SyncResult result = pull();

        assertEquals(0, result.statusChanges());
        Bug bug = f.bugForIssue(1);
        assertEquals(BugStatus.RESOLVED, bug.getStatus());
        assertFalse(bug.getGithubIssueOpen());
    }

    @Test
    void newGitHubCommentsAreCopiedOnce() {
        f.gateway.addExternalComment(1, "octocat", "Looks like a regression");

        SyncResult first = pull();
        SyncResult second = pull();

        assertEquals(1, first.commentsImported());
        assertEquals(0, second.commentsImported());
        Bug bug = f.bugForIssue(1);
        assertEquals(1, bug.getComments().size());
        assertEquals(BugSource.GITHUB, bug.getComments().get(0).getSource());
        assertEquals("octocat", bug.getComments().get(0).getAuthorDisplayName());
    }

    @Test
    void commentsWrittenByBugTrackAreNotCopiedBack() {
        f.gateway.addExternalComment(1, "bot", SyncActions.BOT_PREFIX + "Status changed from new to assigned");

        SyncResult result = pull();

        assertEquals(0, result.commentsImported());
        assertTrue(f.bugForIssue(1).getComments().isEmpty());
    }

    @Test
    void aGitHubFailureIsLoggedAndCounted() {
        List<ExternalIssue> issues = f.gateway.listIssues(f.ref, null);
        f.gateway.failNext(new GatewayException("rate limit", true));

        SyncResult result = puller.pull(f.link, f.ref, issues, null);

        assertEquals(1, result.failed());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getOutcome() == SyncOutcome.FAILED
                && entry.getMessage().contains("issue #1")));
    }

    @Test
    void issuesWithoutABugAreIgnored() {
        f.gateway.addIssue("Never imported", "Details", List.of());

        SyncResult result = pull();

        assertEquals(0, result.failed());
        assertEquals(0, result.statusChanges());
    }
}