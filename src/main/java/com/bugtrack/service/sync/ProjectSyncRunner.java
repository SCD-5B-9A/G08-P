package com.bugtrack.service.sync;

/**
 * Something that can synchronize one project with GitHub. The background scheduler depends on
 * this small interface instead of the full sync service.
 */
@FunctionalInterface
public interface ProjectSyncRunner {

    /**
     * Synchronizes one project, doing nothing if it has no link or synchronization is off.
     *
     * @param projectId the project
     * @return what the run did
     */
    SyncResult runSync(int projectId);
}