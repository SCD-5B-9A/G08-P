package com.bugtrack.controller;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.User;

/** The screens that the sidebar can open, each with the permission needed to see it. */
public enum Screen {

    /** The list of bugs with search and filters. */
    BOARD("bug board", Action.VIEW_BUGS),
    /** The form that reports a new bug. */
    REPORT_BUG("report a bug", Action.REPORT_BUG),
    /** The dashboard and reports. */
    REPORTS("reports", Action.VIEW_REPORTS),
    /** The GitHub link, sync log and "Sync now". */
    GITHUB_SYNC("github sync", Action.SYNC_GITHUB),
    /** Project management. */
    PROJECTS("projects", Action.MANAGE_PROJECTS),
    /** User and role management. */
    USERS("users", Action.MANAGE_USERS),
    /** The user's in-app notifications. */
    NOTIFICATIONS("notifications", Action.VIEW_NOTIFICATIONS);

    private final String title;
    private final Action required;

    Screen(String title, Action required) {
        this.title = title;
        this.required = required;
    }

    /** {@return the lower-case name shown in the sidebar and as the screen title} */
    public String title() {
        return title;
    }

    /**
     * Tells whether a user may open this screen. This only hides the entry; the services still
     * enforce the permission.
     *
     * @param user the user
     * @return {@code true} if the user holds the required permission
     */
    public boolean isAvailableTo(User user) {
        return user.canPerform(required);
    }
}