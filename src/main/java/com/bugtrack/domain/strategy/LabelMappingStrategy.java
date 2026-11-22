package com.bugtrack.domain.strategy;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Severity;
import java.util.List;

/**
 * Decides how GitHub labels and BugTrack severity and status translate into each other.
 * New rules can be added as new implementations without changing existing code.
 */
public interface LabelMappingStrategy {

    /**
     * Works out a severity from the labels of a GitHub issue.
     *
     * @param labels the issue's label names, possibly empty
     * @return the matching severity
     */
    Severity severityFor(List<String> labels);

    /**
     * Works out which labels a pushed GitHub issue should carry.
     *
     * @param severity the bug's severity
     * @param status   the bug's current status
     * @return the label names to set on the issue
     */
    List<String> labelsFor(Severity severity, BugStatus status);
}