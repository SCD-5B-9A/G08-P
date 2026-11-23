package com.bugtrack.service.settings;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.Permissions;
import com.bugtrack.util.SerializedFiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Saves and loads each user's {@link UserSettings} as a serialized file in a settings folder. The
 * file name uses the numeric user id, never the username, so a crafted name cannot point outside
 * the folder. A missing or damaged file gives the default settings, so a broken file never stops
 * a user from logging in.
 */
public class SettingsService {

    private static final Logger LOG = Logger.getLogger(SettingsService.class.getName());
    private static final String ALLOWED_CLASSES = SerializedFiles.JAVA_BASICS
            + ";com.bugtrack.domain.**;com.bugtrack.repository.BugFilter;com.bugtrack.service.settings.*";

    private final Path directory;

    /**
     * Creates the service.
     *
     * @param directory the folder that holds the settings files; it is created when first needed
     */
    public SettingsService(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    /**
     * Loads a user's settings.
     *
     * @param actor the user
     * @return the saved settings, or the defaults if there are none or the file is unreadable
     */
    public UserSettings load(User actor) {
        Permissions.requireLoggedIn(actor);
        Path file = fileFor(actor);
        if (!Files.exists(file)) {
            return UserSettings.defaults();
        }
        try {
            return SerializedFiles.read(file, UserSettings.class, ALLOWED_CLASSES);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Settings file " + file.getFileName() + " is unreadable; using defaults", e);
            return UserSettings.defaults();
        }
    }

    /**
     * Saves a user's settings, replacing the earlier ones.
     *
     * @param actor    the user
     * @param settings the settings to save
     * @throws UncheckedIOException if the file cannot be written
     */
    public void save(User actor, UserSettings settings) {
        Permissions.require(actor, Action.SAVE_SETTINGS);
        Objects.requireNonNull(settings, "settings");
        try {
            SerializedFiles.write(fileFor(actor), settings);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save the settings", e);
        }
    }

    private Path fileFor(User actor) {
        return directory.resolve("settings-user-" + actor.getUserId() + ".ser");
    }
}