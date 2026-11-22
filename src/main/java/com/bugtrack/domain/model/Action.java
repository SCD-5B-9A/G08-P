package com.bugtrack.domain.model;

/** Things a user may be allowed to do, used for role-based permission checks. */
public enum Action {
    VIEW_BUGS,
    SEARCH_BUGS,
    ADD_COMMENT,
    VIEW_NOTIFICATIONS,
    SAVE_SETTINGS,
    MANAGE_PROJECTS,
    MANAGE_USERS,
    ASSIGN_BUG,
    SET_PRIORITY,
    LINK_GITHUB,
    PUSH_TO_GITHUB,
    SYNC_GITHUB,
    VIEW_REPORTS,
    EXPORT_REPORT,
    START_WORK,
    RECORD_RESOLUTION,
    SUBMIT_FOR_QA,
    REPORT_BUG,
    SET_SEVERITY,
    VERIFY_FIX,
    CLOSE_BUG,
    REOPEN_BUG
}
