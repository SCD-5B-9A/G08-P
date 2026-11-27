package com.bugtrack.service.settings;

import com.bugtrack.repository.BugFilter;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One user's saved settings (FR-23): display preferences, named search filters and
 * synchronisation preferences. It is immutable; the {@code with...} methods return a changed
 * copy. It deliberately holds no GitHub token: tokens live encrypted in the database only.
 *
 * @param preferences  free-form preferences such as the theme, by name
 * @param savedFilters named bug search filters
 * @param sync         the synchronisation preferences
 */
public record UserSettings(Map<String, String> preferences, Map<String, BugFilter> savedFilters,
                           SyncSettings sync) implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Creates settings. The maps are copied; missing values become empty or the defaults.
     */
    public UserSettings {
        preferences = Collections.unmodifiableMap(
                preferences == null ? new LinkedHashMap<>() : new LinkedHashMap<>(preferences));
        savedFilters = Collections.unmodifiableMap(
                savedFilters == null ? new LinkedHashMap<>() : new LinkedHashMap<>(savedFilters));
        sync = sync == null ? SyncSettings.defaults() : sync;
    }

    /** {@return settings with no preferences, no saved filters and default sync settings} */
    public static UserSettings defaults() {
        return new UserSettings(null, null, null);
    }

    /**
     * Returns a copy with one preference set.
     *
     * @param key   the preference name
     * @param value the preference value
     * @return the changed settings
     */
    public UserSettings withPreference(String key, String value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        Map<String, String> copy = new LinkedHashMap<>(preferences);
        copy.put(key, value);
        return new UserSettings(copy, savedFilters, sync);
    }

    /**
     * Returns a copy with a named filter saved, replacing a filter of the same name.
     *
     * @param name   the filter name
     * @param filter the filter
     * @return the changed settings
     */
    public UserSettings withSavedFilter(String name, BugFilter filter) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A filter needs a name");
        }
        Objects.requireNonNull(filter, "filter");
        Map<String, BugFilter> copy = new LinkedHashMap<>(savedFilters);
        copy.put(name.trim(), filter);
        return new UserSettings(preferences, copy, sync);
    }

    /**
     * Returns a copy without the named filter.
     *
     * @param name the filter name
     * @return the changed settings
     */
    public UserSettings withoutSavedFilter(String name) {
        Map<String, BugFilter> copy = new LinkedHashMap<>(savedFilters);
        copy.remove(name);
        return new UserSettings(preferences, copy, sync);
    }

    /**
     * Returns a copy with other sync settings.
     *
     * @param newSync the new sync settings
     * @return the changed settings
     */
    public UserSettings withSync(SyncSettings newSync) {
        return new UserSettings(preferences, savedFilters, newSync);
    }

    /**
     * Preferences for the GitHub synchronisation.
     *
     * @param enabled             whether synchronisation runs
     * @param pollIntervalSeconds how often GitHub is polled, in seconds
     * @param autoPush            whether local changes are pushed to GitHub automatically
     */
    public record SyncSettings(boolean enabled, int pollIntervalSeconds, boolean autoPush) implements Serializable {

        /** Shortest allowed polling interval, in seconds. */
        public static final int MIN_POLL_SECONDS = 15;
        /** Longest allowed polling interval, in seconds. */
        public static final int MAX_POLL_SECONDS = 3600;
        /** The default polling interval, in seconds. */
        public static final int DEFAULT_POLL_SECONDS = 60;

        private static final long serialVersionUID = 1L;

        /**
         * Creates sync settings.
         *
         * @throws IllegalArgumentException if the interval is outside the allowed range
         */
        public SyncSettings {
            if (pollIntervalSeconds < MIN_POLL_SECONDS || pollIntervalSeconds > MAX_POLL_SECONDS) {
                throw new IllegalArgumentException("The polling interval must be between " + MIN_POLL_SECONDS
                        + " and " + MAX_POLL_SECONDS + " seconds");
            }
        }

        /** {@return sync enabled, polling every 60 seconds, without automatic push} */
        public static SyncSettings defaults() {
            return new SyncSettings(true, DEFAULT_POLL_SECONDS, false);
        }
    }
}