package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.testsupport.SyncFixture;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GitHubIssueImporterTest {

    private SyncFixture f;
    private GitHubIssueImporter importer;

    @BeforeEach
    void setUp() {
        f = new SyncFixture();
        importer = new GitHubIssueImporter(f.tx, f.base.bugs, f.base.projects, f.logs,
                new BugFactory(f.labels), f.duplicates, f.publisher);
    }

    @AfterEach
    void tearDown() {
        f.close();
    }

    private SyncResult importAll() {
        return importer.importNew(f.link, f.gateway.listIssues(f.ref, null));
    }

    @Test
    void newIssuesBecomeNewBugsLinkedToTheIssue() {
        f.gateway.addIssue("Login crashes", "Details", List.of("critical"));

        SyncResult result = importAll();

        assertEquals(1, result.imported());
        Bug bug = f.bugForIssue(1);
        assertEquals(BugStatus.NEW, bug.getStatus());
        assertEquals(BugSource.GITHUB, bug.getSource());
        assertEquals(Severity.CRITICAL, bug.getSeverity());
        assertEquals("Login crashes", bug.getTitle());
        assertEquals("https://github.com/octo/hello/issues/1", bug.getGithubIssueUrl());
        assertTrue(bug.getGithubIssueOpen());
        assertEquals(f.admin.getUserId(), bug.getReporter().getUserId());
        assertNull(bug.getStatusHistory().get(0).getChangedBy());
        assertTrue(bug.getStatusHistory().get(0).getReason().contains("#1"));
        assertTrue(f.log().stream().anyMatch(entry -> entry.getOutcome() == SyncOutcome.SUCCESS
                && entry.getMessage().contains("Imported issue #1")));
    }

    @Test
    void importingTwiceDoesNotCreateDuplicates() {
        f.gateway.addIssue("Login crashes", "Details", List.of());

        importAll();
        SyncResult second = importAll();

        assertEquals(0, second.imported());
        assertEquals(1, f.tx.execute(() -> f.base.bugs.findByProject(f.project.getProjectId())).size());
    }

    @Test
    void pullRequestsAreSkippedAndCounted() {
        f.gateway.addPullRequest("Fix typo");
        f.gateway.addIssue("Real bug", "Details", List.of());

        SyncResult result = importAll();

        assertEquals(1, result.imported());
        assertEquals(1, result.skippedPullRequests());
    }

    @Test
    void similarTitlesAreFlaggedInTheLog() {
        f.reportLocalBug("Login crashes on empty password");
        f.gateway.addIssue("Login crashes on empty password again", "Details", List.of());

        SyncResult result = importAll();

        assertEquals(1, result.imported());
        assertEquals(1, result.possibleDuplicates());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getMessage().contains("possible duplicate")));
    }

    @Test
    void oneBadIssueFailsAloneAndTheRestStillImport() {
        f.gateway.addIssue("   ", "No title", List.of());
        f.gateway.addIssue("Good issue", "Details", List.of());

        SyncResult result = importAll();

        assertEquals(1, result.failed());
        assertEquals(1, result.imported());
        assertEquals(BugStatus.NEW, f.bugForIssue(2).getStatus());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getOutcome() == SyncOutcome.FAILED
                && entry.getMessage().contains("Could not import issue #1")));
    }
}