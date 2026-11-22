package com.bugtrack.domain.factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.strategy.DefaultLabelMapping;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class BugFactoryTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final User developer = new Developer("dev", "hash", "Dev User", null);
    private final User tester = new QATester("qa", "hash", "QA User", null);
    private final Project project = new Project("BugTrack", null, admin);
    private final BugFactory factory = new BugFactory(new DefaultLabelMapping());

    private ExternalIssue issue(String title, String body, List<String> labels, boolean pullRequest) {
        return new ExternalIssue(12, title, body, "https://github.com/o/r/issues/12",
                labels, pullRequest, true, Instant.now());
    }

    @Test
    void formBugStartsAsNewLocalBugWithItsFirstAuditEntry() {
        Bug bug = factory.createFromForm(project, tester, "  Crash on save ", "The app crashes",
                " 1. Open 2. Save ", "Windows 11", null, Severity.CRITICAL);

        assertEquals("Crash on save", bug.getTitle());
        assertEquals("1. Open 2. Save", bug.getStepsToReproduce());
        assertEquals(BugStatus.NEW, bug.getStatus());
        assertEquals(BugSource.LOCAL, bug.getSource());
        assertEquals(1, bug.getStatusHistory().size());
        StatusHistory first = bug.getStatusHistory().get(0);
        assertNull(first.getOldStatus());
        assertEquals(BugStatus.NEW, first.getNewStatus());
        assertSame(tester, first.getChangedBy());
    }

    @Test
    void blankOptionalFieldsAreStoredAsNothing() {
        Bug bug = factory.createFromForm(project, tester, "Title", "Text", "  ", "", null, Severity.MINOR);
        assertNull(bug.getStepsToReproduce());
        assertNull(bug.getEnvironment());
        assertNull(bug.getAttachmentPath());
    }

    @Test
    void onlyTestersMayReportBugsFromTheForm() {
        assertThrows(PermissionDeniedException.class,
                () -> factory.createFromForm(project, developer, "Title", "Text", null, null, null, Severity.MINOR));
        assertThrows(PermissionDeniedException.class,
                () -> factory.createFromForm(project, admin, "Title", "Text", null, null, null, Severity.MINOR));
    }

    @Test
    void archivedProjectsAcceptNoNewBugs() {
        project.archive();
        assertThrows(IllegalStateException.class,
                () -> factory.createFromForm(project, tester, "Title", "Text", null, null, null, Severity.MINOR));
        assertThrows(IllegalStateException.class,
                () -> factory.createFromGitHubIssue(project, admin, issue("Title", "Text", List.of(), false)));
    }

    @Test
    void gitHubIssueBecomesALinkedNewBugWithMappedSeverity() {
        Bug bug = factory.createFromGitHubIssue(project, admin,
                issue("Crash on save", "It crashes", List.of("bug", "critical"), false));

        assertEquals(BugSource.GITHUB, bug.getSource());
        assertEquals(BugStatus.NEW, bug.getStatus());
        assertEquals(Severity.CRITICAL, bug.getSeverity());
        assertEquals(12, bug.getGithubIssueNumber());
        assertEquals("https://github.com/o/r/issues/12", bug.getGithubIssueUrl());
        assertSame(admin, bug.getReporter());
        StatusHistory first = bug.getStatusHistory().get(0);
        assertNull(first.getChangedBy());
        assertEquals("Imported from GitHub issue #12", first.getReason());
    }

    @Test
    void importedIssueWithoutBodyOrWithLongTitleIsMadeValid() {
        Bug bug = factory.createFromGitHubIssue(project, admin,
                issue("x".repeat(300), null, List.of(), false));
        assertEquals(200, bug.getTitle().length());
        assertEquals("(No description on GitHub.)", bug.getDescription());
        assertEquals(Severity.MAJOR, bug.getSeverity());
    }

    @Test
    void pullRequestsAreNotImported() {
        assertThrows(IllegalArgumentException.class,
                () -> factory.createFromGitHubIssue(project, admin, issue("PR", "Text", List.of(), true)));
    }
}