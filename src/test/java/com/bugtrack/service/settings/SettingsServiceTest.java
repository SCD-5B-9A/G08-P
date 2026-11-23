package com.bugtrack.service.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.BugFilter;
import com.bugtrack.service.settings.UserSettings.SyncSettings;
import com.bugtrack.testsupport.ServiceFixture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsServiceTest {

    @TempDir
    Path dir;

    private ServiceFixture fixture;
    private SettingsService service;
    private User developer;
    private User tester;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        service = new SettingsService(dir.resolve("settings"));
        developer = fixture.developer("dev");
        tester = fixture.tester("qa");
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    @Test
    void usersWithoutASavedFileGetTheDefaults() {
        assertEquals(UserSettings.defaults(), service.load(developer));
        assertTrue(service.load(developer).preferences().isEmpty());
        assertEquals(SyncSettings.DEFAULT_POLL_SECONDS, service.load(developer).sync().pollIntervalSeconds());
    }

    @Test
    void settingsSurviveASaveAndLoad() {
        BugFilter filter = BugFilter.none().withStatus(BugStatus.NEW).withTitleContains("login");
        UserSettings settings = UserSettings.defaults()
                .withPreference("theme", "dark")
                .withSavedFilter("New login bugs", filter)
                .withSync(new SyncSettings(true, 120, true));

        service.save(developer, settings);

        UserSettings loaded = service.load(developer);
        assertEquals(settings, loaded);
        assertEquals("dark", loaded.preferences().get("theme"));
        assertEquals(filter, loaded.savedFilters().get("New login bugs"));
    }

    @Test
    void theLatestSaveWinsAndEachUserHasHisOwnFile() {
        service.save(developer, UserSettings.defaults().withPreference("theme", "dark"));
        service.save(developer, UserSettings.defaults().withPreference("theme", "light"));

        assertEquals("light", service.load(developer).preferences().get("theme"));
        assertTrue(service.load(tester).preferences().isEmpty());
    }

    @Test
    void aDamagedFileGivesTheDefaultsInsteadOfAnError() throws IOException {
        service.save(developer, UserSettings.defaults().withPreference("theme", "dark"));
        Files.write(dir.resolve("settings").resolve("settings-user-" + developer.getUserId() + ".ser"),
                new byte[] {9, 9, 9});

        assertEquals(UserSettings.defaults(), service.load(developer));
    }

    @Test
    void settingsAreCheckedWhenTheyAreBuilt() {
        assertThrows(IllegalArgumentException.class, () -> new SyncSettings(true, SyncSettings.MIN_POLL_SECONDS - 1, false));
        assertThrows(IllegalArgumentException.class, () -> new SyncSettings(true, SyncSettings.MAX_POLL_SECONDS + 1, false));
        assertThrows(IllegalArgumentException.class, () -> UserSettings.defaults().withSavedFilter(" ", BugFilter.none()));
        assertThrows(UnsupportedOperationException.class, () -> UserSettings.defaults().preferences().put("a", "b"));
        assertTrue(UserSettings.defaults().withSavedFilter("x", BugFilter.none()).withoutSavedFilter("x")
                .savedFilters().isEmpty());
    }

    @Test
    void aLoggedInUserIsRequiredAndNoTokenIsKept() {
        assertThrows(IllegalArgumentException.class, () -> service.load(null));
        assertThrows(IllegalArgumentException.class, () -> service.save(null, UserSettings.defaults()));

        boolean hasTokenField = Arrays.stream(UserSettings.class.getRecordComponents()).anyMatch(c -> isToken(c.getName()))
                || Arrays.stream(SyncSettings.class.getRecordComponents()).anyMatch(c -> isToken(c.getName()));
        assertTrue(!hasTokenField, "Settings must never hold the GitHub token");
    }

    private static boolean isToken(String name) {
        return name.toLowerCase().contains("token");
    }
}