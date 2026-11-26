package com.bugtrack.service.sync;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.SyncDirection;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.domain.strategy.DuplicateDetectionStrategy;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;

/**
 * Imports new GitHub issues as bugs in status New (FR-15). Pull requests are skipped, issues that
 * already have a bug are left to the change puller, and a title that looks like an existing bug
 * is flagged in the sync log (FR-24). Each issue is imported in its own transaction, so one bad
 * issue rolls back alone (NFR-4).
 */
public class GitHubIssueImporter {

    private final TransactionManager transactions;
    private final BugRepository bugs;
    private final ProjectRepository projects;
    private final SyncLogRepository logs;
    private final BugFactory factory;
    private final DuplicateDetectionStrategy duplicates;
    private final BugEventPublisher publisher;

    /**
     * Creates the importer.
     *
     * @param transactions the transaction manager
     * @param bugs         the bug repository
     * @param projects     the project repository
     * @param logs         the sync log repository
     * @param factory      builds bugs from issues
     * @param duplicates   finds bugs with similar titles
     * @param publisher    tells listeners about new bugs
     */
    public GitHubIssueImporter(TransactionManager transactions, BugRepository bugs,
                               ProjectRepository projects, SyncLogRepository logs, BugFactory factory,
                               DuplicateDetectionStrategy duplicates, BugEventPublisher publisher) {
        this.transactions = transactions;
        this.bugs = bugs;
        this.projects = projects;
        this.logs = logs;
        this.factory = factory;
        this.duplicates = duplicates;
        this.publisher = publisher;
    }

    /**
     * Imports the issues that have no bug yet.
     *
     * @param link   the linked repository
     * @param issues the issues fetched from GitHub
     * @return what was imported, skipped and failed
     */
    public SyncResult importNew(GitHubLink link, List<ExternalIssue> issues) {
        int imported = 0;
        int skipped = 0;
        int possibleDuplicates = 0;
        int failed = 0;
        for (ExternalIssue issue : issues) {
            if (issue.pullRequest()) {
                skipped++;
                continue;
            }
            try {
                int outcome = transactions.execute(() -> importOne(link, issue));
                if (outcome >= 0) {
                    imported++;
                }
                if (outcome == 1) {
                    possibleDuplicates++;
                }
            } catch (RuntimeException e) {
                failed++;
                logFailure(link, issue, e);
            }
        }
        return new SyncResult(imported, skipped, possibleDuplicates, 0, 0, 0, failed);
    }

    private int importOne(GitHubLink link, ExternalIssue issue) {
        int projectId = link.getProject().getProjectId();
        if (bugs.findByGitHubIssue(projectId, issue.number()).isPresent()) {
            return -1;
        }
        Project project = projects.findById(projectId)
                .orElseThrow(() -> new IllegalStateException("Project " + projectId + " no longer exists"));
        List<Bug> similar = duplicates.findPossibleDuplicates(issue.title(), bugs.findByProject(projectId));
        Bug bug = factory.createFromGitHubIssue(project, project.getCreatedBy(), issue);
        bug.recordGitHubIssueState(true);
        Bug saved = bugs.save(bug);
        BugEvent event = BugEvent.created(saved, null, BugSource.GITHUB);
        publisher.publish(event);
        transactions.afterCommit(() -> publisher.publishAfterCommit(event));
        String note = "Imported issue #" + issue.number() + " as BT-" + saved.getBugId() + " (New)";
        if (!similar.isEmpty()) {
            note += "; possible duplicate of BT-" + similar.get(0).getBugId();
        }
        logs.save(new SyncLog(link, saved, SyncDirection.IMPORT, SyncOutcome.SUCCESS, note));
        return similar.isEmpty() ? 0 : 1;
    }

    private void logFailure(GitHubLink link, ExternalIssue issue, RuntimeException error) {
        transactions.run(() -> logs.save(new SyncLog(link, null, SyncDirection.IMPORT, SyncOutcome.FAILED,
                "Could not import issue #" + issue.number() + ": " + error.getMessage())));
    }
}