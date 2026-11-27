package com.bugtrack.service.bug;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Resolution;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.domain.strategy.DuplicateDetectionStrategy;
import com.bugtrack.repository.BugFilter;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.BugSearchRepository;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import java.util.List;

/**
 * The bug lifecycle use cases (FR-5 to FR-12): report, assign, start work, record the
 * resolution, submit for QA, verify, close, reopen, comment, view and search. The state rules
 * themselves live in the {@link Bug} entity and its states; this service loads the data, runs
 * each use case in one transaction and tells the {@link BugEventPublisher} what happened.
 *
 * <p>Every change publishes a {@link BugEvent} twice: inside the transaction, where a listener
 * that throws rolls the change back, and again after the commit.
 */
public class BugService {

    private final TransactionManager transactions;
    private final BugRepository bugs;
    private final BugSearchRepository search;
    private final ProjectRepository projects;
    private final UserRepository users;
    private final BugFactory factory;
    private final DuplicateDetectionStrategy duplicateDetection;
    private final BugEventPublisher publisher;

    /**
     * Creates the service.
     *
     * @param transactions       the transaction manager
     * @param bugs               the bug repository
     * @param search             the bug search repository
     * @param projects           the project repository
     * @param users              the user repository
     * @param factory            creates bugs from the report form
     * @param duplicateDetection finds bugs with similar titles
     * @param publisher          tells listeners what happened to a bug
     */
    public BugService(TransactionManager transactions, BugRepository bugs, BugSearchRepository search,
                      ProjectRepository projects, UserRepository users, BugFactory factory,
                      DuplicateDetectionStrategy duplicateDetection, BugEventPublisher publisher) {
        this.transactions = transactions;
        this.bugs = bugs;
        this.search = search;
        this.projects = projects;
        this.users = users;
        this.factory = factory;
        this.duplicateDetection = duplicateDetection;
        this.publisher = publisher;
    }

    /**
     * Reports a new bug from the report form.
     *
     * @param actor            the user reporting it
     * @param projectId        the project the bug belongs to
     * @param title            the short title
     * @param description      what is wrong
     * @param stepsToReproduce optional steps to reproduce
     * @param environment      optional environment details
     * @param attachmentPath   optional path of an attached file
     * @param severity         how severe the reporter thinks it is
     * @return the new bug, in status NEW
     * @throws NotFoundException if the project does not exist
     */
    public Bug reportBug(User actor, int projectId, String title, String description,
                         String stepsToReproduce, String environment, String attachmentPath,
                         Severity severity) {
        Permissions.require(actor, Action.REPORT_BUG);
        return transactions.execute(() -> {
            User reporter = load(actor);
            Project project = projects.findById(projectId)
                    .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
            Bug bug = bugs.save(factory.createFromForm(project, reporter, title, description,
                    stepsToReproduce, environment, attachmentPath, severity));
            fire(BugEvent.created(bug, reporter, BugSource.LOCAL));
            return bug;
        });
    }

    /**
     * Finds bugs of a project whose titles look like a title about to be reported, so the
     * reporter can be warned before creating a duplicate.
     *
     * @param actor     the user asking
     * @param projectId the project to look in
     * @param title     the title of the new report
     * @return the possible duplicates, possibly empty
     */
    public List<Bug> findPossibleDuplicates(User actor, int projectId, String title) {
        Permissions.require(actor, Action.VIEW_BUGS);
        return transactions.execute(
                () -> duplicateDetection.findPossibleDuplicates(title, bugs.findByProject(projectId)));
    }

    /**
     * Assigns a bug to a developer. Assigning an assigned bug reassigns it.
     *
     * @param actor       the manager assigning it
     * @param bugId       the bug
     * @param developerId the developer who gets it, who must be active
     * @return the assigned bug
     * @throws IllegalArgumentException if the user is not an active developer
     * @throws NotFoundException        if the bug or the user does not exist
     */
    public Bug assignBug(User actor, int bugId, int developerId) {
        Permissions.require(actor, Action.ASSIGN_BUG);
        return transactions.execute(() -> {
            User assigner = load(actor);
            Bug bug = find(bugId);
            User developer = users.findById(developerId)
                    .orElseThrow(() -> new NotFoundException("User not found: " + developerId));
            if (developer.getRole() != Role.DEVELOPER) {
                throw new IllegalArgumentException(developer.getFullName() + " is not a developer");
            }
            if (!developer.isActive()) {
                throw new IllegalArgumentException(developer.getFullName() + " is not active");
            }
            int before = bug.getStatusHistory().size();
            bug.assignTo(developer, assigner);
            List<StatusHistory> history = bug.getStatusHistory();
            for (int i = before; i < history.size(); i++) {
                fire(BugEvent.statusChanged(bug, history.get(i), BugSource.LOCAL));
            }
            return bug;
        });
    }

    /**
     * Starts work on a bug. Only the assigned developer can do this.
     *
     * @param actor the developer
     * @param bugId the bug
     * @return the bug, now in progress
     */
    public Bug startWork(User actor, int bugId) {
        return changeStatus(actor, bugId, BugStatus.IN_PROGRESS, null);
    }

    /**
     * Records how a bug was fixed. At least one resolution is needed before the bug can be
     * submitted for QA.
     *
     * @param actor              the developer recording it
     * @param bugId              the bug
     * @param rootCause          what caused the bug
     * @param fixDescription     what was done to fix it
     * @param affectedComponents optional list of components that changed
     * @return the new resolution
     */
    public Resolution recordResolution(User actor, int bugId, String rootCause, String fixDescription,
                                       String affectedComponents) {
        Permissions.require(actor, Action.RECORD_RESOLUTION);
        return transactions.execute(() -> {
            User developer = load(actor);
            return find(bugId).addResolution(developer, rootCause, fixDescription, affectedComponents);
        });
    }

    /**
     * Submits a fixed bug to QA. A resolution must have been recorded.
     *
     * @param actor the assigned developer
     * @param bugId the bug
     * @return the bug, now resolved
     */
    public Bug submitForQa(User actor, int bugId) {
        return changeStatus(actor, bugId, BugStatus.RESOLVED, null);
    }

    /**
     * Confirms that the fix works.
     *
     * @param actor the user verifying
     * @param bugId the bug
     * @return the verified bug
     */
    public Bug verifyFix(User actor, int bugId) {
        return changeStatus(actor, bugId, BugStatus.VERIFIED, null);
    }

    /**
     * Closes a verified bug.
     *
     * @param actor the user closing it
     * @param bugId the bug
     * @return the closed bug
     */
    public Bug closeBug(User actor, int bugId) {
        return changeStatus(actor, bugId, BugStatus.CLOSED, null);
    }

    /**
     * Reopens a bug that is not fixed after all.
     *
     * @param actor  the user reopening it
     * @param bugId  the bug
     * @param reason why it is reopened; required
     * @return the reopened bug
     */
    public Bug reopenBug(User actor, int bugId, String reason) {
        return changeStatus(actor, bugId, BugStatus.REOPENED, reason);
    }

    /**
     * Sets the priority of a bug.
     *
     * @param actor    the manager setting it
     * @param bugId    the bug
     * @param priority the new priority
     * @return the changed bug
     */
    public Bug setPriority(User actor, int bugId, Priority priority) {
        Permissions.require(actor, Action.SET_PRIORITY);
        return transactions.execute(() -> {
            Bug bug = find(bugId);
            bug.setPriority(priority);
            return bug;
        });
    }

    /**
     * Sets the severity of a bug.
     *
     * @param actor    the user setting it
     * @param bugId    the bug
     * @param severity the new severity
     * @return the changed bug
     */
    public Bug setSeverity(User actor, int bugId, Severity severity) {
        Permissions.require(actor, Action.SET_SEVERITY);
        return transactions.execute(() -> {
            Bug bug = find(bugId);
            bug.setSeverity(severity);
            return bug;
        });
    }

    /**
     * Adds a comment to a bug.
     *
     * @param actor the author
     * @param bugId the bug
     * @param body  the comment text
     * @return the new comment
     */
    public Comment addComment(User actor, int bugId, String body) {
        Permissions.require(actor, Action.ADD_COMMENT);
        return transactions.execute(() -> {
            User author = load(actor);
            Bug bug = find(bugId);
            Comment comment = bug.addComment(author, body);
            fire(BugEvent.commentAdded(bug, comment));
            return comment;
        });
    }

    /**
     * Loads a bug with its comments, history and resolutions.
     *
     * @param actor the user asking
     * @param bugId the bug
     * @return the bug with its details loaded
     * @throws NotFoundException if the bug does not exist
     */
    public Bug getBugDetails(User actor, int bugId) {
        Permissions.require(actor, Action.VIEW_BUGS);
        return transactions.execute(() -> bugs.findByIdWithDetails(bugId)
                .orElseThrow(() -> new NotFoundException("Bug not found: " + bugId)));
    }

    /**
     * Lists the bugs of a project.
     *
     * @param actor     the user asking
     * @param projectId the project
     * @return the project's bugs
     */
    public List<Bug> listBugs(User actor, int projectId) {
        Permissions.require(actor, Action.VIEW_BUGS);
        return transactions.execute(() -> bugs.findByProject(projectId));
    }

    /**
     * Lists the bugs assigned to a user.
     *
     * @param actor the user whose assigned bugs are listed
     * @return the assigned bugs
     */
    public List<Bug> listAssignedTo(User actor) {
        Permissions.require(actor, Action.VIEW_BUGS);
        return transactions.execute(() -> bugs.findByAssignee(actor.getUserId()));
    }

    /**
     * Searches bugs with a combination of filters.
     *
     * @param actor  the user searching
     * @param filter the filters; {@code null} means no filters
     * @return the matching bugs
     */
    public List<Bug> search(User actor, BugFilter filter) {
        Permissions.require(actor, Action.SEARCH_BUGS);
        BugFilter effective = filter == null ? BugFilter.none() : filter;
        return transactions.execute(() -> search.search(effective));
    }

    private Bug changeStatus(User actor, int bugId, BugStatus target, String reason) {
        Permissions.requireLoggedIn(actor);
        return transactions.execute(() -> {
            User user = load(actor);
            Bug bug = find(bugId);
            StatusHistory change = bug.changeStatus(target, user, reason);
            fire(BugEvent.statusChanged(bug, change, BugSource.LOCAL));
            return bug;
        });
    }

    private void fire(BugEvent event) {
        publisher.publish(event);
        transactions.afterCommit(() -> publisher.publishAfterCommit(event));
    }

    private Bug find(int bugId) {
        return bugs.findById(bugId).orElseThrow(() -> new NotFoundException("Bug not found: " + bugId));
    }

    private User load(User actor) {
        return users.findById(actor.getUserId())
                .orElseThrow(() -> new NotFoundException("User not found: " + actor.getUserId()));
    }
}