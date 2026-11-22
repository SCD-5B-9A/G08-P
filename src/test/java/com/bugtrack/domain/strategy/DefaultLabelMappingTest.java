package com.bugtrack.domain.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Severity;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DefaultLabelMappingTest {

    private final DefaultLabelMapping mapping = new DefaultLabelMapping();

    @ParameterizedTest
    @CsvSource({
            "critical, CRITICAL",
            "Blocker, CRITICAL",
            "severity:major, MAJOR",
            "high, MAJOR",
            "minor, MINOR",
            "priority/low, MINOR",
            "trivial, TRIVIAL",
            "Typo, TRIVIAL"})
    void knownLabelsMapToASeverity(String label, Severity expected) {
        assertEquals(expected, mapping.severityFor(List.of(label)));
    }

    @Test
    void theMostSevereLabelWins() {
        assertEquals(Severity.CRITICAL, mapping.severityFor(List.of("minor", "bug", "critical")));
    }

    @Test
    void unknownOrMissingLabelsDefaultToMajor() {
        assertEquals(Severity.MAJOR, mapping.severityFor(List.of("bug", "help wanted")));
        assertEquals(Severity.MAJOR, mapping.severityFor(List.of()));
        assertEquals(Severity.MAJOR, mapping.severityFor(null));
    }

    @Test
    void pushedIssuesGetSeverityAndStatusLabels() {
        assertEquals(List.of("bugtrack", "severity:critical", "status:in-progress"),
                mapping.labelsFor(Severity.CRITICAL, BugStatus.IN_PROGRESS));
    }
}