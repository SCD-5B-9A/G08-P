package com.bugtrack.service.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.testsupport.ServiceFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserServiceTest {

    private ServiceFixture fixture;
    private UserService service;
    private AuthService auth;
    private User admin;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        service = new UserService(fixture.tx, fixture.users, fixture.bugs, fixture.hasher);
        auth = new AuthService(fixture.tx, fixture.logins, fixture.users, fixture.hasher);
        admin = fixture.admin("admin");
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    @Test
    void managersCreateUsersOfEveryRoleWithHashedPasswords() {
        User developer = service.createUser(admin, "new.dev", "password123", "New Dev", null, Role.DEVELOPER);
        User tester = service.createUser(admin, "new.qa", "password123", "New QA", "qa@example.com", Role.QA);
        User manager = service.createUser(admin, "new.admin", "password123", "New Admin", null, Role.ADMIN);

        assertInstanceOf(Developer.class, developer);
        assertInstanceOf(QATester.class, tester);
        assertEquals(Role.ADMIN, manager.getRole());
        assertNotEquals("password123", developer.getPasswordHash());
        assertTrue(fixture.hasher.verify("password123", developer.getPasswordHash()));
        assertEquals("new.dev", auth.login("new.dev", "password123").getUsername());
    }

    @Test
    void onlyManagersCreateUsers() {
        User developer = fixture.developer("dev");
        assertThrows(PermissionDeniedException.class,
                () -> service.createUser(developer, "other", "password123", "Other", null, Role.QA));
    }

    @Test
    void usernamesMustBeUniqueAndWellFormed() {
        service.createUser(admin, "taken", "password123", "Taken", null, Role.QA);
        assertThrows(DuplicateException.class,
                () -> service.createUser(admin, "taken", "password123", "Again", null, Role.QA));
        assertThrows(IllegalArgumentException.class,
                () -> service.createUser(admin, "ab", "password123", "Short", null, Role.QA));
        assertThrows(IllegalArgumentException.class,
                () -> service.createUser(admin, "has space", "password123", "Space", null, Role.QA));
    }

    @Test
    void passwordsAndRolesAreValidated() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createUser(admin, "someone", "short", "Someone", null, Role.QA));
        assertThrows(IllegalArgumentException.class,
                () -> service.createUser(admin, "someone", "password123", "Someone", null, null));
    }

    @Test
    void theInitialAdministratorIsCreatedOnlyOnce() {
        ServiceFixture empty = new ServiceFixture();
        try {
            UserService emptyService = new UserService(empty.tx, empty.users, empty.bugs, empty.hasher);
            assertTrue(emptyService.createInitialAdminIfNoUsers("admin", "password123", "First Admin"));
            assertFalse(emptyService.createInitialAdminIfNoUsers("admin2", "password123", "Second Admin"));
            assertEquals(Role.ADMIN, empty.tx.execute(() -> empty.users.findByUsername("admin")).orElseThrow().getRole());
            assertEquals(1, empty.tx.execute(() -> empty.users.findAll()).size());
        } finally {
            empty.close();
        }
    }

    @Test
    void usersEditThemselvesAndManagersEditAnyone() {
        User dev = fixture.developer("dev");
        User other = fixture.developer("other");

        assertEquals("Renamed", service.updateProfile(dev, dev.getUserId(), "Renamed", "d@example.com").getFullName());
        assertEquals("By Admin", service.updateProfile(admin, other.getUserId(), "By Admin", null).getFullName());
        assertThrows(PermissionDeniedException.class,
                () -> service.updateProfile(dev, other.getUserId(), "Hacked", null));
        assertThrows(NotFoundException.class, () -> service.updateProfile(admin, 9999, "Nobody", null));
    }

    @Test
    void managersChangeRoles() {
        User dev = fixture.developer("dev");
        User changed = service.changeRole(admin, dev.getUserId(), Role.QA);
        assertInstanceOf(QATester.class, changed);
        assertEquals(Role.QA, changed.getRole());
    }

    @Test
    void managersCannotChangeOrDeactivateThemselves() {
        assertThrows(IllegalArgumentException.class,
                () -> service.changeRole(admin, admin.getUserId(), Role.DEVELOPER));
        assertThrows(IllegalArgumentException.class, () -> service.setActive(admin, admin.getUserId(), false));
    }

    @Test
    void aDeveloperWithOpenBugsKeepsTheDeveloperRole() {
        User dev = fixture.developer("dev");
        User tester = fixture.tester("qa");
        Project project = fixture.project("BugTrack", admin);
        Bug bug = new Bug(project, tester, "Crash", "Text", Severity.MAJOR);
        bug.assignTo(dev, admin);
        fixture.save(bug);

        assertThrows(IllegalStateException.class, () -> service.changeRole(admin, dev.getUserId(), Role.QA));
    }

    @Test
    void deactivatedUsersCannotLogInUntilReactivated() {
        service.createUser(admin, "dev", "password123", "Dev", null, Role.DEVELOPER);
        int id = fixture.tx.execute(() -> fixture.users.findByUsername("dev")).orElseThrow().getUserId();

        service.setActive(admin, id, false);
        assertThrows(AuthenticationException.class, () -> auth.login("dev", "password123"));

        service.setActive(admin, id, true);
        assertEquals("dev", auth.login("dev", "password123").getUsername());
    }

    @Test
    void managersResetPasswords() {
        service.createUser(admin, "dev", "password123", "Dev", null, Role.DEVELOPER);
        int id = fixture.tx.execute(() -> fixture.users.findByUsername("dev")).orElseThrow().getUserId();

        service.resetPassword(admin, id, "brand-new-pass");

        assertThrows(AuthenticationException.class, () -> auth.login("dev", "password123"));
        assertEquals("dev", auth.login("dev", "brand-new-pass").getUsername());
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(admin, id, "short"));
        User dev = fixture.developer("plain");
        assertThrows(PermissionDeniedException.class, () -> service.resetPassword(dev, id, "another-pass"));
    }

    @Test
    void usersChangeTheirOwnPasswordWithTheOldOne() {
        service.createUser(admin, "dev", "password123", "Dev", null, Role.DEVELOPER);
        User dev = auth.login("dev", "password123");

        assertThrows(AuthenticationException.class, () -> service.changeOwnPassword(dev, "wrong-old", "new-password"));
        assertThrows(IllegalArgumentException.class, () -> service.changeOwnPassword(dev, "password123", "short"));

        service.changeOwnPassword(dev, "password123", "new-password");
        assertEquals("dev", auth.login("dev", "new-password").getUsername());
    }

    @Test
    void listingAccountsNeedsManagerRights() {
        fixture.developer("dev");
        assertEquals(2, service.listAll(admin).size());
        assertThrows(PermissionDeniedException.class, () -> service.listAll(fixture.developer("other")));
        assertEquals(2, service.listByRole(Role.DEVELOPER).size());
    }
}