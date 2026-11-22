package com.bugtrack.repository;

import com.bugtrack.domain.model.SyncQueueItem;
import java.util.List;

/**
 * Stores the GitHub updates that failed and wait to be retried.
 */
public interface SyncQueueRepository {

    /**
     * Saves a new queue item or updates an existing one.
     *
     * @param item the item to save
     * @return the saved item
     */
    SyncQueueItem save(SyncQueueItem item);

    /**
     * Lists the pending items of a link.
     *
     * @param linkId the GitHub link id
     * @return the pending items, oldest first
     */
    List<SyncQueueItem> findPending(int linkId);
}