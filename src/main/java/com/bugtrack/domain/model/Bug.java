package com.bugtrack.domain.model;

import com.bugtrack.domain.exception.IllegalTransitionException;
import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.state.BugStates;
import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A reported defect. A bug belongs to a project, is reported by a tester, may be assigned
 * to a developer and owns its discussion thread, audit trail and resolution records.
 *
 * <p>The lifecycle status can only be changed through the lifecycle code, never by a plain
 * setter, so that illegal transitions are rejected in one place.
 */
@Entity
@Table(name = "bugs", uniqueConstraints = @UniqueConstraint(
        name = "uq_bugs_issue", columnNames = {"project_id", "github_issue_number"}))
public class Bug {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "bug_id")
    private Integer bugId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    @ManyToOne
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "steps_to_reproduce", columnDefinition = "TEXT")
    private String stepsToReproduce;

    @Column(name = "environment", length = 200)
    private String environment;

    @Column(name = "attachment_path", length = 500)
    private String attachmentPath;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority")
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private BugStatus status = BugStatus.NEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    private BugSource source = BugSource.LOCAL;

    @Column(name = "github_issue_number")
    private Integer githubIssueNumber;

    @Column(name = "github_issue_url", length = 300)
    private String githubIssueUrl;

    @Column(name = "github_issue_open")
    private Boolean githubIssueOpen;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @OneToMany(mappedBy = "bug", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, commentId ASC")
    private List<Comment> comments = new ArrayList<>();

    @OneToMany(mappedBy = "bug", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC, historyId ASC")
    private List<StatusHistory> statusHistory = new ArrayList<>();

    @OneToMany(mappedBy = "bug", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("resolvedAt ASC, resolutionId ASC")
    private List<Resolution> resolutions = new ArrayList<>();

    /** Required by Hibernate. */
    protected Bug() {
    }

    /**
     * Creates a new bug in status {@link BugStatus#NEW} with source {@link BugSource#LOCAL}.
     *
     * @param project     the project the bug belongs to
     * @param reporter    the user who reports it
     * @param title       a short title, not blank
     * @param description what went wrong, not blank
     * @param severity    how severe the bug is
     */
    public Bug(Project project, User reporter, String title, String description, Severity severity) {
        if (project == null || reporter == null || severity == null) {
            throw new IllegalArgumentException("project, reporter and severity are required");
        }
        this.project = project;
        this.reporter = reporter;
        this.title = requireText(title, "title");
        this.description = requireText(description, "description");
        this.severity = severity;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * Tells whether the bug is still open, meaning it has not been closed yet.
     *
     * @return {@code true} unless the status is {@link BugStatus#CLOSED}
     */
    public boolean isOpen() {
        return status != BugStatus.CLOSED;
    }

    /**
     * Adds a comment written in BugTrack to the discussion thread.
     *
     * @param author the user writing the comment
     * @param body   the comment text, not blank
     * @return the new comment
     */
    public Comment addComment(User author, String body) {
        Comment comment = new Comment(this, author, null, body, BugSource.LOCAL, null);
        comments.add(comment);
        return comment;
    }

    /**
     * Adds a comment that was written on GitHub to the discussion thread.
     *
     * @param authorName      the GitHub login of the author
     * @param body            the comment text, not blank
     * @param githubCommentId the id of the comment on GitHub
     * @return the new comment
     */
    public Comment addGitHubComment(String authorName, String body, long githubCommentId) {
        Comment comment = new Comment(this, null, authorName, body, BugSource.GITHUB, githubCommentId);
        comments.add(comment);
        return comment;
    }

    /**
     * Records how the bug was fixed.
     *
     * @param resolvedBy         the developer who fixed it
     * @param rootCause          the root cause, not blank
     * @param fixDescription     what was changed, not blank
     * @param affectedComponents optional list of affected components
     * @return the new resolution record
     */
    public Resolution addResolution(User resolvedBy, String rootCause, String fixDescription,
                                    String affectedComponents) {
        Resolution resolution = new Resolution(this, resolvedBy, rootCause, fixDescription, affectedComponents);
        resolutions.add(resolution);
        return resolution;
    }

    /**
     * Appends an entry to the audit trail. The lifecycle code calls this on every status change.
     *
     * @param changedBy the user who caused the change, or {@code null} for a system change
     * @param oldStatus the previous status, or {@code null} when the bug is created
     * @param newStatus the new status
     * @param reason    optional reason, for example why a bug was reopened
     * @return the new history entry
     */
    public StatusHistory recordStatusChange(User changedBy, BugStatus oldStatus, BugStatus newStatus,
                                            String reason) {
        StatusHistory entry = new StatusHistory(this, changedBy, oldStatus, newStatus, reason);
        statusHistory.add(entry);
        return entry;
    }

    /**
     * Moves the bug to a new status on behalf of a user. This is the only way for a user to
     * change a status; it checks the lifecycle, the user's permission and the extra rules
     * (only the assigned developer works on a bug, a reopen needs a reason, and a fix needs a
     * recorded resolution before it goes to QA). Use {@link #assignTo(User, User)} to assign.
     *
     * @param target the requested status, not {@code ASSIGNED}
     * @param actor  the user making the change
     * @param reason optional reason, required when reopening
     * @return the audit-trail entry that was recorded
     * @throws IllegalTransitionException if the lifecycle does not allow the move
     * @throws PermissionDeniedException  if the user's role may not make the move
     * @throws IllegalArgumentException   if the actor is missing, the target is ASSIGNED, or a
     *                                    reopen has no reason
     */
    public StatusHistory changeStatus(BugStatus target, User actor, String reason) {
        if (target == BugStatus.ASSIGNED) {
            throw new IllegalArgumentException("Use assignTo(developer, actor) to assign a bug");
        }
        return transition(target, actor, reason);
    }

    /**
     * Assigns the bug to a developer and moves it to ASSIGNED. A bug that is already assigned
     * can be reassigned.
     *
     * @param developer the developer who will work on the bug
     * @param actor     the manager making the assignment
     * @throws IllegalArgumentException   if the assignee is not a developer
     * @throws IllegalTransitionException if the bug is in a status that cannot be assigned
     * @throws PermissionDeniedException  if the actor may not assign bugs
     */
    public void assignTo(User developer, User actor) {
        if (developer == null || developer.getRole() != Role.DEVELOPER) {
            throw new IllegalArgumentException("A bug can only be assigned to a developer");
        }
        transition(BugStatus.ASSIGNED, actor, "Assigned to " + developer.getFullName());
        this.assignee = developer;
    }

    /**
     * Moves the bug because of something that happened on GitHub. GitHub may only mark a bug
     * as Resolved (issue closed) or Reopened (issue reopened); it can never verify or close
     * a bug, so QA verification cannot be bypassed.
     *
     * @param target the requested status
     * @param reason what happened on GitHub
     * @return the audit-trail entry that was recorded, with no user attached
     * @throws IllegalTransitionException if GitHub may not make this move
     */
    public StatusHistory changeStatusFromGitHub(BugStatus target, String reason) {
        if (!BugStates.of(status).canMoveFromGitHubTo(target)) {
            throw new IllegalTransitionException(status, target);
        }
        return applyTransition(target, null, reason);
    }

    private StatusHistory transition(BugStatus target, User actor, String reason) {
        if (actor == null) {
            throw new IllegalArgumentException("actor is required");
        }
        if (!BugStates.of(status).canMoveTo(target)) {
            throw new IllegalTransitionException(status, target);
        }
        Action required = BugStates.of(target).getEntryAction();
        if (required != null && !actor.canPerform(required)) {
            throw new PermissionDeniedException(actor, required);
        }
        boolean developerStep = target == BugStatus.IN_PROGRESS || target == BugStatus.RESOLVED;
        if (developerStep && !actor.equals(assignee)) {
            throw new PermissionDeniedException("Only the assigned developer can move a bug to " + target);
        }
        if (target == BugStatus.REOPENED && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("A reason is required to reopen a bug");
        }
        if (target == BugStatus.RESOLVED && resolutions.isEmpty()) {
            throw new IllegalTransitionException(
                    "Record the root cause and fix before submitting the bug for QA");
        }
        return applyTransition(target, actor, reason);
    }

    private StatusHistory applyTransition(BugStatus target, User actor, String reason) {
        BugStatus previous = status;
        status = target;
        if (target == BugStatus.CLOSED) {
            closedAt = LocalDateTime.now();
        } else if (previous == BugStatus.CLOSED) {
            closedAt = null;
        }
        return recordStatusChange(actor, previous, target, reason);
    }
    /**
     * Links the bug to a GitHub issue.
     *
     * @param issueNumber the issue number on GitHub
     * @param issueUrl    the web address of the issue
     */
    public void linkToGitHubIssue(int issueNumber, String issueUrl) {
        this.githubIssueNumber = issueNumber;
        this.githubIssueUrl = issueUrl;
    }

    /**
     * Remembers whether the linked GitHub issue was open or closed the last time BugTrack saw
     * it. The sync compares this with the issue it fetches, so it can tell a real change on
     * GitHub from an issue that is simply still in the state BugTrack left it in.
     *
     * @param open {@code true} if the issue was open, {@code false} if it was closed
     */
    public void recordGitHubIssueState(boolean open) {
        this.githubIssueOpen = open;
    }
    /**
     * Assigns the bug directly. Package-private on purpose: the lifecycle code moves the bug
     * to ASSIGNED, so other layers must not assign without a status change.
     *
     * @param assignee the developer, or {@code null}
     */
    void setAssignee(User assignee) {
        this.assignee = assignee;
    }

    /** {@return the database id, or {@code null} before the bug is saved} */
    public Integer getBugId() {
        return bugId;
    }

    /** {@return the project the bug belongs to} */
    public Project getProject() {
        return project;
    }

    /** {@return the user who reported the bug} */
    public User getReporter() {
        return reporter;
    }

    /** {@return the assigned developer, or {@code null}} */
    public User getAssignee() {
        return assignee;
    }

    /** {@return the title} */
    public String getTitle() {
        return title;
    }

    /**
     * Changes the title.
     *
     * @param title the new title, not blank
     */
    public void setTitle(String title) {
        this.title = requireText(title, "title");
    }

    /** {@return the description} */
    public String getDescription() {
        return description;
    }

    /**
     * Changes the description.
     *
     * @param description the new description, not blank
     */
    public void setDescription(String description) {
        this.description = requireText(description, "description");
    }

    /** {@return the steps to reproduce, possibly {@code null}} */
    public String getStepsToReproduce() {
        return stepsToReproduce;
    }

    /**
     * Sets the steps to reproduce.
     *
     * @param stepsToReproduce the steps
     */
    public void setStepsToReproduce(String stepsToReproduce) {
        this.stepsToReproduce = stepsToReproduce;
    }

    /** {@return the environment, possibly {@code null}} */
    public String getEnvironment() {
        return environment;
    }

    /**
     * Sets the environment the bug was seen in.
     *
     * @param environment the environment description
     */
    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    /** {@return the attachment path, possibly {@code null}} */
    public String getAttachmentPath() {
        return attachmentPath;
    }

    /**
     * Sets the path of an attached file.
     *
     * @param attachmentPath the file path
     */
    public void setAttachmentPath(String attachmentPath) {
        this.attachmentPath = attachmentPath;
    }

    /** {@return the severity} */
    public Severity getSeverity() {
        return severity;
    }

    /**
     * Changes the severity.
     *
     * @param severity the new severity, not {@code null}
     */
    public void setSeverity(Severity severity) {
        if (severity == null) {
            throw new IllegalArgumentException("severity must not be null");
        }
        this.severity = severity;
    }

    /** {@return the priority, or {@code null} if a manager has not set one yet} */
    public Priority getPriority() {
        return priority;
    }

    /**
     * Sets the priority.
     *
     * @param priority the new priority
     */
    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    /** {@return the current lifecycle status} */
    public BugStatus getStatus() {
        return status;
    }

    /** {@return where the bug came from} */
    public BugSource getSource() {
        return source;
    }

    /**
     * Sets where the bug came from.
     *
     * @param source {@link BugSource#LOCAL} or {@link BugSource#GITHUB}
     */
    public void setSource(BugSource source) {
        this.source = source;
    }

    /** {@return the GitHub issue number, or {@code null}} */
    public Integer getGithubIssueNumber() {
        return githubIssueNumber;
    }

    /** {@return the GitHub issue address, or {@code null}} */
    public String getGithubIssueUrl() {
        return githubIssueUrl;
    }

    /**
     * {@return {@code true} if the linked GitHub issue was last seen open, {@code false} if it
     * was last seen closed, or {@code null} if that is not known yet}
     */
    public Boolean getGithubIssueOpen() {
        return githubIssueOpen;
    }

    /** {@return when the bug was created} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** {@return when the bug was last changed} */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /** {@return when the bug was closed, or {@code null}} */
    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    /** {@return the discussion thread, oldest first, read-only} */
    public List<Comment> getComments() {
        return Collections.unmodifiableList(comments);
    }

    /** {@return the audit trail, oldest first, read-only} */
    public List<StatusHistory> getStatusHistory() {
        return Collections.unmodifiableList(statusHistory);
    }

    /** {@return the resolution records, oldest first, read-only} */
    public List<Resolution> getResolutions() {
        return Collections.unmodifiableList(resolutions);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Bug)) {
            return false;
        }
        Bug that = (Bug) other;
        return getBugId() != null && getBugId().equals(that.getBugId());
    }

    @Override
    public int hashCode() {
        return Bug.class.hashCode();
    }

    @Override
    public String toString() {
        return "Bug{" + bugId + ", " + title + ", " + status + "}";
    }
}