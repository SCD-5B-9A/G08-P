package com.bugtrack.domain.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import java.util.List;
import org.junit.jupiter.api.Test;

class TitleSimilarityStrategyTest {

    private final TitleSimilarityStrategy strategy = new TitleSimilarityStrategy();
    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final Project project = new Project("BugTrack", null, admin);

    private Bug bugTitled(String title) {
        return new Bug(project, admin, title, "Description", Severity.MINOR);
    }

    @Test
    void identicalTitlesAreFullySimilar() {
        assertEquals(1.0, strategy.similarity("App crash on save", "app CRASH on save!"), 0.0001);
    }

    @Test
    void unrelatedTitlesHaveNoSimilarity() {
        assertEquals(0.0, strategy.similarity("App crash on save", "Login button misaligned"), 0.0001);
    }

    @Test
    void emptyTitlesHaveNoSimilarity() {
        assertEquals(0.0, strategy.similarity("", "App crash"), 0.0001);
        assertEquals(0.0, strategy.similarity(null, null), 0.0001);
    }

    @Test
    void similarBugsAreFoundMostSimilarFirst() {
        Bug exact = bugTitled("App crash on save");
        Bug close = bugTitled("App crash on save button");
        Bug unrelated = bugTitled("Login page misaligned");

        List<Bug> found = strategy.findPossibleDuplicates("App crash on save", List.of(close, unrelated, exact));

        assertEquals(List.of(exact, close), found);
    }

    @Test
    void nothingIsFoundWhenNothingIsSimilar() {
        assertTrue(strategy.findPossibleDuplicates("Totally new problem",
                List.of(bugTitled("App crash on save"))).isEmpty());
    }

    @Test
    void invalidThresholdsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TitleSimilarityStrategy(0));
        assertThrows(IllegalArgumentException.class, () -> new TitleSimilarityStrategy(1.5));
    }
}