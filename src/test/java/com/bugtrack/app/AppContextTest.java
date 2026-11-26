package com.bugtrack.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import com.bugtrack.testsupport.TestDatabase;
import com.bugtrack.util.TokenEncryptor;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks that the composition root wires the layers and prepares the first login.
 */
class AppContextTest {

    @TempDir
    Path settingsDirectory;

    private TestDatabase database;

    @BeforeEach
    void setUp() {
        database = new TestDatabase();
    }

    @AfterEach
    void tearDown() {
        if (database.sessionFactory().isOpen()) {
            database.close();
        }
    }

    private AppContext newContext() {
        return AppContext.create(database.sessionFactory(),
                new TokenEncryptor("a-long-secret-used-only-in-tests"), settingsDirectory);
    }

    @Test
    void firstStartCreatesAnAdministratorWhoCanLogIn() {
        AppContext context = newContext();

        User admin = context.authService().login(
                AppContext.INITIAL_ADMIN_USERNAME, AppContext.INITIAL_ADMIN_PASSWORD);

        assertEquals(Role.ADMIN, admin.getRole());
        assertEquals(AppContext.INITIAL_ADMIN_USERNAME,
                context.authService().requireCurrentUser().getUsername());
    }

    @Test
    void startingAgainDoesNotCreateAnotherAdministrator() {
        newContext();
        AppContext second = newContext();

        boolean created = second.userService()
                .createInitialAdminIfNoUsers("other", "another-password", "Other Admin");

        assertFalse(created);
    }

    @Test
    void everyServiceIsWired() {
        AppContext context = newContext();

        assertNotNull(context.transactions());
        assertNotNull(context.tokenEncryptor());
        assertNotNull(context.publisher());
        assertNotNull(context.authService());
        assertNotNull(context.userService());
        assertNotNull(context.projectService());
        assertNotNull(context.bugService());
        assertNotNull(context.notificationService());
        assertNotNull(context.reportService());
        assertNotNull(context.settingsService());
        assertNotNull(context.gitHubLinkService());
        assertNotNull(context.gitHubSyncService());
        assertNotNull(context.syncScheduler());
    }

    @Test
    void closeShutsTheDatabaseDownAndCanBeRepeated() {
        AppContext context = newContext();

        context.close();
        context.close();

        assertFalse(database.sessionFactory().isOpen());
    }

    @Test
    void defaultSettingsFolderIsInsideTheUserHome() {
        Path folder = AppContext.defaultSettingsDirectory();

        assertEquals(Path.of(System.getProperty("user.home")), folder.getParent());
    }
}