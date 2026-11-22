package com.bugtrack.repository;

import com.bugtrack.domain.model.SyncLog;
import java.util.List;

/**
 * Stores the synchronization log.
 */
public interface SyncLogRepository {

    /**
     * Saves a log entry.
     *
     * @param entry the entry to save
     * @return the saved entry
     */
    SyncLog save(SyncLog entry);

    /**
     * Lists the latest log entries of a link.
     *
     * @param linkId the GitHub link id
     * @param limit  the maximum number of entries
     * @return the entries, newest first
     */
    List<SyncLog> findRecent(int linkId, int limit);
}