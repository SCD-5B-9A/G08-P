package com.bugtrack.domain.model;

/** Result of a GitHub synchronization step. */
public enum SyncOutcome {
    SUCCESS,
    FAILED,
    QUEUED
}
