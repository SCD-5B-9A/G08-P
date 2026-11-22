package com.bugtrack.util;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Holds the database and security settings read from the local properties file.
 *
 * <p>The file {@value #DEFAULT_FILE} is git-ignored so passwords and secrets
 * never reach the repository. The {@link #toString()} method deliberately
 * leaves out the password and the secret.
 */
public final class DbConfig {

    /** Name of the local configuration file in the working directory. */
    public static final String DEFAULT_FILE = "bugtrack.local.properties";

    private final String url;
    private final String user;
    private final String password;
    private final String secret;

    private DbConfig(String url, String user, String password, String secret) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.secret = secret;
    }

    /**
     * Loads the configuration from {@value #DEFAULT_FILE} in the working directory.
     *
     * @return the loaded configuration
     * @throws IllegalStateException if the file is missing
     * @throws IllegalArgumentException if a required key is missing
     */
    public static DbConfig load() {
        return load(Path.of(DEFAULT_FILE));
    }

    /**
     * Loads the configuration from the given properties file.
     *
     * @param file path of the properties file
     * @return the loaded configuration
     * @throws IllegalStateException if the file does not exist
     * @throws IllegalArgumentException if a required key is missing
     */
    public static DbConfig load(Path file) {
        if (!Files.exists(file)) {
            throw new IllegalStateException("Config file not found: " + file.toAbsolutePath()
                    + ". Copy " + DEFAULT_FILE + ".example to " + DEFAULT_FILE
                    + " and fill in your values.");
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read config file " + file, e);
        }
        return fromProperties(properties);
    }

    /**
     * Builds a configuration from already loaded properties.
     *
     * @param properties properties containing {@code db.url}, {@code db.user},
     *                   {@code db.password} and {@code security.secret}
     * @return the configuration
     * @throws IllegalArgumentException if a required key is missing
     */
    public static DbConfig fromProperties(Properties properties) {
        return new DbConfig(
                require(properties, "db.url"),
                require(properties, "db.user"),
                properties.getProperty("db.password", "").trim(),
                require(properties, "security.secret"));
    }

    private static String require(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required setting: " + key);
        }
        return value.trim();
    }

    /**
     * Returns the JDBC connection URL.
     *
     * @return the JDBC URL
     */
    public String getUrl() {
        return url;
    }

    /**
     * Returns the database user name.
     *
     * @return the database user
     */
    public String getUser() {
        return user;
    }

    /**
     * Returns the database password.
     *
     * @return the database password
     */
    public String getPassword() {
        return password;
    }

    /**
     * Returns the secret used to derive the token encryption key.
     *
     * @return the application secret
     */
    public String getSecret() {
        return secret;
    }

    @Override
    public String toString() {
        return "DbConfig{url=" + url + ", user=" + user + "}";
    }
}