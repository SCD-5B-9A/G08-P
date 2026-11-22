package com.bugtrack.domain.strategy;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Severity;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Default label rules. Labels such as {@code critical}, {@code severity:major} or
 * {@code minor} map to a severity; if several match, the most severe wins; if none match, the
 * bug is treated as {@link Severity#MAJOR} until a tester triages it.
 */
public class DefaultLabelMapping implements LabelMappingStrategy {

    private static final Severity DEFAULT_SEVERITY = Severity.MAJOR;

    private static final Map<String, Severity> KEYWORDS = Map.ofEntries(
            Map.entry("critical", Severity.CRITICAL),
            Map.entry("blocker", Severity.CRITICAL),
            Map.entry("major", Severity.MAJOR),
            Map.entry("high", Severity.MAJOR),
            Map.entry("minor", Severity.MINOR),
            Map.entry("low", Severity.MINOR),
            Map.entry("trivial", Severity.TRIVIAL),
            Map.entry("cosmetic", Severity.TRIVIAL),
            Map.entry("typo", Severity.TRIVIAL));

    @Override
    public Severity severityFor(List<String> labels) {
        Severity result = null;
        if (labels != null) {
            for (String label : labels) {
                Severity found = KEYWORDS.get(normalize(label));
                if (found != null && (result == null || found.ordinal() < result.ordinal())) {
                    result = found;
                }
            }
        }
        return result != null ? result : DEFAULT_SEVERITY;
    }

    @Override
    public List<String> labelsFor(Severity severity, BugStatus status) {
        return List.of("bugtrack",
                "severity:" + severity.name().toLowerCase(Locale.ROOT),
                "status:" + status.name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }

    private static String normalize(String label) {
        String text = label == null ? "" : label.toLowerCase(Locale.ROOT).trim();
        return text.replaceFirst("^(severity|priority)\\s*[:/-]\\s*", "");
    }
}