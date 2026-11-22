package com.bugtrack.domain.strategy;

import com.bugtrack.domain.model.Bug;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Compares titles by the share of words they have in common (Jaccard similarity). Words
 * shorter than three letters are ignored.
 */
public class TitleSimilarityStrategy implements DuplicateDetectionStrategy {

    /** Similarity at or above which two titles are considered duplicates. */
    public static final double DEFAULT_THRESHOLD = 0.6;

    private final double threshold;

    /** Creates a strategy with the {@linkplain #DEFAULT_THRESHOLD default threshold}. */
    public TitleSimilarityStrategy() {
        this(DEFAULT_THRESHOLD);
    }

    /**
     * Creates a strategy with a custom threshold.
     *
     * @param threshold the minimum similarity, greater than 0 and at most 1
     */
    public TitleSimilarityStrategy(double threshold) {
        if (threshold <= 0 || threshold > 1) {
            throw new IllegalArgumentException("threshold must be between 0 (exclusive) and 1");
        }
        this.threshold = threshold;
    }

    @Override
    public List<Bug> findPossibleDuplicates(String title, Collection<Bug> existing) {
        return existing.stream()
                .map(bug -> new Scored(bug, similarity(title, bug.getTitle())))
                .filter(scored -> scored.score() >= threshold)
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .map(Scored::bug)
                .collect(Collectors.toList());
    }

    /**
     * Measures how similar two titles are.
     *
     * @param first  the first title
     * @param second the second title
     * @return a value from 0 (nothing in common) to 1 (same words)
     */
    public double similarity(String first, String second) {
        Set<String> a = words(first);
        Set<String> b = words(second);
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        Set<String> common = new HashSet<>(a);
        common.retainAll(b);
        Set<String> all = new HashSet<>(a);
        all.addAll(b);
        return (double) common.size() / all.size();
    }

    private static Set<String> words(String text) {
        Set<String> result = new HashSet<>();
        if (text != null) {
            for (String word : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
                if (word.length() >= 3) {
                    result.add(word);
                }
            }
        }
        return result;
    }

    private record Scored(Bug bug, double score) {
    }
}