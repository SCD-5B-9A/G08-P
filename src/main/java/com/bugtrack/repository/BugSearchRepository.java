package com.bugtrack.repository;

import com.bugtrack.domain.model.Bug;
import java.util.List;

/**
 * Searches bugs with a parameterized query (NFR-3, FR-12).
 */
public interface BugSearchRepository {

    /**
     * Finds the bugs that match every condition of the filter.
     *
     * @param filter the conditions; an empty filter matches all bugs
     * @return the matching bugs, newest first
     */
    List<Bug> search(BugFilter filter);
}