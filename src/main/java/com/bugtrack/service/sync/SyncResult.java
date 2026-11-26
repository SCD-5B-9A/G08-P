package com.bugtrack.service.sync;

import java.util.ArrayList;
import java.util.List;

/**
 * The counts of one synchronization run.
 *
 * @param imported            new bugs created from GitHub issues
 * @param skippedPullRequests pull requests that were ignored
 * @param possibleDuplicates  imported bugs whose title looks like an existing bug
 * @param statusChanges       bugs whose status changed because of GitHub
 * @param commentsImported    comments copied from GitHub
 * @param pushed              updates sent to GitHub
 * @param failed              steps that failed
 */
public record SyncResult(int imported, int skippedPullRequests, int possibleDuplicates,
                         int statusChanges, int commentsImported, int pushed, int failed) {

    /** {@return a result with every count at zero} */
    public static SyncResult none() {
        return new SyncResult(0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * Adds two results together.
     *
     * @param other the result to add
     * @return the sum of both results
     */
    public SyncResult plus(SyncResult other) {
        return new SyncResult(imported + other.imported, skippedPullRequests + other.skippedPullRequests,
                possibleDuplicates + other.possibleDuplicates, statusChanges + other.statusChanges,
                commentsImported + other.commentsImported, pushed + other.pushed, failed + other.failed);
    }

    /** {@return {@code true} if nothing happened} */
    public boolean isEmpty() {
        return equals(none());
    }

    /** {@return a short human-readable summary such as "3 imported as New, 1 updates pushed"} */
    public String summary() {
        List<String> parts = new ArrayList<>();
        add(parts, imported, "imported as New");
        add(parts, skippedPullRequests, "pull requests skipped");
        add(parts, possibleDuplicates, "possible duplicates flagged");
        add(parts, statusChanges, "status changes from GitHub");
        add(parts, commentsImported, "comments copied");
        add(parts, pushed, "updates pushed");
        add(parts, failed, "failed");
        return parts.isEmpty() ? "nothing to do" : String.join(", ", parts);
    }

    private static void add(List<String> parts, int count, String text) {
        if (count > 0) {
            parts.add(count + " " + text);
        }
    }
}