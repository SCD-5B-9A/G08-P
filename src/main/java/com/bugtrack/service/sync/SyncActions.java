package com.bugtrack.service.sync;

/**
 * The kinds of update that wait in the sync queue, and the marker that BugTrack puts on the
 * comments it writes to GitHub.
 */
public final class SyncActions {

    /** Opens a GitHub issue for a bug. */
    public static final String CREATE_ISSUE = "CREATE_ISSUE";

    /** Replaces the labels of the issue with the bug's severity and status labels. */
    public static final String SET_LABELS = "SET_LABELS";

    /** Adds a comment that tells GitHub about a status change; the payload is the text. */
    public static final String STATUS_COMMENT = "STATUS_COMMENT";

    /** Opens or closes the issue; the payload is {@code open} or {@code closed}. */
    public static final String SET_STATE = "SET_STATE";

    /** Copies a local comment to the issue; the payload is the comment id. */
    public static final String ADD_COMMENT = "ADD_COMMENT";

    /** Starts every comment that BugTrack writes on GitHub, so it is never imported back. */
    public static final String BOT_PREFIX = "[BugTrack] ";

    /** How many failed attempts a queued update gets before it is given up. */
    public static final int MAX_RETRIES = 5;

    private SyncActions() {
    }
}