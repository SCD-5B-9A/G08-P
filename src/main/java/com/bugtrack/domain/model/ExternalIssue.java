package com.bugtrack.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * An issue as read from an external tracker such as GitHub, independent of that tracker's API.
 *
 * @param number      the issue number in the tracker
 * @param title       the issue title
 * @param body        the issue text, possibly {@code null}
 * @param url         the web address of the issue
 * @param labels      the label names, never {@code null}
 * @param pullRequest {@code true} if this is a pull request rather than a real issue
 * @param open        {@code true} if the issue is open
 * @param updatedAt   when the issue was last changed
 */
public record ExternalIssue(int number, String title, String body, String url, List<String> labels,
                            boolean pullRequest, boolean open, Instant updatedAt) {

    /** Copies the label list so the record cannot be changed afterwards. */
    public ExternalIssue {
        labels = labels == null ? List.of() : List.copyOf(labels);
    }
}