package com.bugtrack.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DbConfigTest {

    private static Properties validProperties() {
        Properties properties = new Properties();
        properties.setProperty("db.url", "jdbc:h2:mem:test");
        properties.setProperty("db.user", "sa");
        properties.setProperty("db.password", "pw");
        properties.setProperty("security.secret", "s3cret");
        return properties;
    }

    @Test
    void loadsAllValuesFromFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("test.properties");
        Files.writeString(file,
                "db.url=jdbc:h2:mem:test\ndb.user=sa\ndb.password=pw\nsecurity.secret=s3cret\n");

        DbConfig config = DbConfig.load(file);

        assertEquals("jdbc:h2:mem:test", config.getUrl());
        assertEquals("sa", config.getUser());
        assertEquals("pw", config.getPassword());
        assertEquals("s3cret", config.getSecret());
    }

    @Test
    void missingFileGivesHelpfulMessage(@TempDir Path dir) {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> DbConfig.load(dir.resolve("nope.properties")));
        assertTrue(error.getMessage().contains("bugtrack.local.properties.example"));
    }

    @Test
    void missingRequiredKeyIsRejected() {
        Properties properties = validProperties();
        properties.remove("db.user");
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> DbConfig.fromProperties(properties));
        assertTrue(error.getMessage().contains("db.user"));
    }

    @Test
    void emptyPasswordIsAllowed() {
        Properties properties = validProperties();
        properties.remove("db.password");
        assertEquals("", DbConfig.fromProperties(properties).getPassword());
    }

    @Test
    void toStringDoesNotLeakSecrets() {
        String text = DbConfig.fromProperties(validProperties()).toString();
        assertFalse(text.contains("pw"));
        assertFalse(text.contains("s3cret"));
    }
}