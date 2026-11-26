package com.bugtrack.service.sync;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.SyncDirection;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.integration.gateway.IssueReader;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.TransactionManager;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Applies changes made on GitHub to bugs that are already linked to an issue (FR-17, FR-18,
 * FR-19). A closed issue moves a bug to Resolved (Ready for QA), never to Closed, and a reopened
 * issue moves it to Reopened. The last known open or closed state of the issue, stored on the bug,
 * tells a real change on GitHub from an issue that BugTrack left in its own state. Comments are
 * copied once; comments written by BugTrack are never copied back.
 */
public class GitHubChangePuller {

    private static final Set<BugStatus> NOT_YET_RESOLVED = EnumSet.of(BugStatus.NEW, BugStatus.ASSIGNED,
            BugStatus.IN_PROGRESS, BugStatus.REOPENED);
    private static final Set<BugStatus> RESOLVED_OR_LATER = EnumSet.of(BugStatus.RESOLVED,
            BugStatus.VERIFIED, BugStatus.CLOSED);

    private final TransactionManager transactions;
    private final IssueReader reader;
    private final BugRepository bugs;
    private final SyncLogRepository logs;
    private final BugEventPublisher publisher;

    /**
     * Creates the puller.
     *
     * @param transactions the transaction manager
     * @param reader       the gateway that reads from GitHub
     * @param bugs         the bug repository
     * @param logs         the sync log repository
     * @param publisher    tells listeners about changes
     */
    public GitHubChangePuller(TransactionManager transactions, IssueReader reader, BugRepository bugs,
                              SyncLogRepository logs, BugEventPublisher publisher) {
        this.transactions = transactions;
        this.reader = reader;
        this.bugs = bugs;
        this.logs = logs;
        this.publisher = publisher;
    }

    /**
     * Applies the state and the new comments of each issue to its bug. Each issue runs in its own
     * transaction, so a failure rolls back that issue only.
     *
     * @param link   the linked repository
     * @param ref    the repository and its token
     * @param issues the issues fetched from GitHub
     * @param since  the time from which comments are read, or {@code null} for all
     * @return what changed and what failed
     */
    public SyncResult pull(GitHubLink link, RepositoryRef ref, List<ExternalIssue> issues, Instant since) {
        int projectId = link.getProject().getProjectId();
        int changes = 0;
        int comments = 0;
        int failed = 0;
        for (ExternalIssue issue : issues) {
            if (issue.pullRequest()) {
                continue;
            }
            try {
                List<ExternalComment> fetched = reader.listComments(ref, issue.number(), since);
                int[] counts = transactions.execute(() -> applyOne(link, projectId, issue, fetched));
                changes += counts[0];
                comments += counts[1];
            } catch (RuntimeException e) {
                failed++;
                logFailure(link, issue, e);
            }
        }
        return new SyncResult(0, 0, 0, changes, comments, 0, failed);
    }

    private int[] applyOne(GitHubLink link, int projectId, ExternalIssue issue, List<ExternalComment> fetched) {
        Optional<Bug> found = bugs.findByGitHubIssue(projectId, issue.number());
        if (found.isEmpty()) {
            return new int[] {0, 0};
        }
        Bug bug = found.get();
        int changed = applyState(link, bug, issue);
        int added = applyComments(bug, fetched);
        bugs.save(bug);
        return new int[] {changed, added};
    }

    private int applyState(GitHubLink link, Bug bug, ExternalIssue issue) {
        Boolean known = bug.getGithubIssueOpen();
        BugStatus target = null;
        String reason = null;
        if (!issue.open() && !Boolean.FALSE.equals(known) && NOT_YET_RESOLVED.contains(bug.getStatus())) {
            target = BugStatus.RESOLVED;
            reason = "GitHub issue #" + issue.number() + " was closed";
        } else if (issue.open() && Boolean.FALSE.equals(known) && RESOLVED_OR_LATER.contains(bug.getStatus())) {
            target = BugStatus.REOPENED;
            reason = "GitHub issue #" + issue.number() + " was reopened";
        }
        int changed = 0;
        if (target != null) {
            StatusHistory change = bug.changeStatusFromGitHub(target, reason);
            fire(BugEvent.statusChanged(bug, change, BugSource.GITHUB));
            String effect = target == BugStatus.RESOLVED ? "Resolved (Ready for QA)" : "Reopened";
            logs.save(new SyncLog(link, bug, SyncDirection.IMPORT, SyncOutcome.SUCCESS,
                    "Issue #" + issue.number() + (issue.open() ? " reopened" : " closed") + " on GitHub -> BT-"
                            + bug.getBugId() + " " + effect));
            changed = 1;
        }
        bug.recordGitHubIssueState(issue.open());
        return changed;
    }

    private int applyComments(Bug bug, List<ExternalComment> fetched) {
        int added = 0;
        for (ExternalComment external : fetched) {
            String body = external.body() == null ? "" : external.body();
            if (body.startsWith(SyncActions.BOT_PREFIX) || bugs.hasGitHubComment(bug.getBugId(), external.id())) {
                continue;
            }
            Comment comment = bug.addGitHubComment(external.author(), body, external.id());
            fire(BugEvent.commentAdded(bug, comment));
            added++;
        }
        return added;
    }

    private void fire(BugEvent event) {
        publisher.publish(event);
        transactions.afterCommit(() -> publisher.publishAfterCommit(event));
    }

    private void logFailure(GitHubLink link, ExternalIssue issue, RuntimeException error) {
        transactions.run(() -> logs.save(new SyncLog(link, null, SyncDirection.IMPORT, SyncOutcome.FAILED,
                "Could not apply the changes of issue #" + issue.number() + ": " + error.getMessage())));
    }
}