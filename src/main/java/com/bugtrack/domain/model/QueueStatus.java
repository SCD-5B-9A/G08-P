package com.bugtrack.domain.model;

/** State of an item in the GitHub sync retry queue. */
public enum QueueStatus {
    PENDING,
    DONE,
    FAILED
}
