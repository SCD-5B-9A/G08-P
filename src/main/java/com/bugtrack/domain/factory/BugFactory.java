package com.bugtrack.domain.factory;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.strategy.LabelMappingStrategy;
import java.util.Objects;

/**
 * Builds bugs from the report form or from a GitHub issue, so that defaults, validation and
 * the first audit-trail entry are the same for both sources.
 */
public class BugFactory {

    private static final int MAX_TITLE_LENGTH = 200;
    private static final String EMPTY_BODY_TEXT = "(No description on GitHub.)";

    private final LabelMappingStrategy labelMapping;

    /**
     * Creates a factory.
     *
     * @param labelMapping the rule used to turn GitHub labels into a severity
     */
    public BugFactory(LabelMappingStrategy labelMapping) {
        this.labelMapping = Objects.requireNonNull(labelMapping, "labelMapping");
    }

    /**
     * Builds a bug from the report form.
     *
     * @param project          the project the bug belongs to, must not be archived
     * @param reporter         the tester reporting the bug
     * @param title            a short title
     * @param description      what went wrong
     * @param stepsToReproduce optional steps, blank is stored as nothing
     * @param environment      optional environment, blank is stored as nothing
     * @param attachmentPath   optional attachment path, blank is stored as nothing
     * @param severity         the severity chosen by the tester
     * @return a new, unsaved bug in status NEW with its first audit-trail entry
     * @throws PermissionDeniedException if the reporter may not report bugs
     * @throws IllegalStateException     if the project is archived
     */
    public Bug createFromForm(Project project, User reporter, String title, String description,
                              String stepsToReproduce, String environment, String attachmentPath,
                              Severity severity) {
        requireActive(project);
        if (reporter == null) {
            throw new IllegalArgumentException("reporter is required");
        }
        if (!reporter.canPerform(Action.REPORT_BUG)) {
            throw new PermissionDeniedException(reporter, Action.REPORT_BUG);
        }
        Bug bug = new Bug(project, reporter, title, description, severity);
        bug.setStepsToReproduce(blankToNull(stepsToReproduce));
        bug.setEnvironment(blankToNull(environment));
        bug.setAttachmentPath(blankToNull(attachmentPath));
        bug.recordStatusChange(reporter, null, BugStatus.NEW, "Reported");
        return bug;
    }

    /**
     * Builds a bug from an issue found on GitHub. The severity comes from the issue's labels.
     *
     * @param project  the project the bug belongs to, must not be archived
     * @param importer the user recorded as reporter (the manager who linked the repository)
     * @param issue    the GitHub issue; pull requests are rejected
     * @return a new, unsaved bug in status NEW, linked to the issue
     * @throws IllegalArgumentException if the issue is a pull request
     * @throws IllegalStateException    if the project is archived
     */
    public Bug createFromGitHubIssue(Project project, User importer, ExternalIssue issue) {
        requireActive(project);
        if (importer == null || issue == null) {
            throw new IllegalArgumentException("importer and issue are required");
        }
        if (issue.pullRequest()) {
            throw new IllegalArgumentException("Pull requests are not imported");
        }
        String title = issue.title() == null ? null : abbreviate(issue.title().trim(), MAX_TITLE_LENGTH);
        String description = blankToNull(issue.body()) == null ? EMPTY_BODY_TEXT : issue.body();
        Bug bug = new Bug(project, importer, title, description, labelMapping.severityFor(issue.labels()));
        bug.setSource(BugSource.GITHUB);
        bug.linkToGitHubIssue(issue.number(), issue.url());
        bug.recordStatusChange(null, null, BugStatus.NEW, "Imported from GitHub issue #" + issue.number());
        return bug;
    }

    private static void requireActive(Project project) {
        if (project == null) {
            throw new IllegalArgumentException("project is required");
        }
        if (project.isArchived()) {
            throw new IllegalStateException("Project is archived: " + project.getName());
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String abbreviate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }
}