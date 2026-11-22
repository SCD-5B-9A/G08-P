package com.bugtrack.domain.strategy;

import com.bugtrack.domain.model.Bug;
import java.util.Collection;
import java.util.List;

/**
 * Finds bugs that look like duplicates of a new report. It works for reports from the form
 * and for imported GitHub issues alike.
 */
public interface DuplicateDetectionStrategy {

    /**
     * Finds existing bugs that are similar to a new title.
     *
     * @param title    the title of the new bug
     * @param existing the bugs to compare against
     * @return the possible duplicates, most similar first
     */
    List<Bug> findPossibleDuplicates(String title, Collection<Bug> existing);
}