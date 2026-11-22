package com.bugtrack.domain.observer;

/**
 * The kinds of things that can happen to a bug and that listeners may care about.
 */
public enum BugEventType {
    CREATED,
    STATUS_CHANGED,
    COMMENT_ADDED
}