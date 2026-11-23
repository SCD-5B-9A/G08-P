package com.bugtrack.service.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import com.bugtrack.testsupport.ServiceFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private ServiceFixture fixture;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        auth = new AuthService(fixture.tx, fixture.logins, fixture.users, fixture.hasher);
        fixture.save(new Developer("dev", fixture.hasher.hash("secret-pass"), "Dev User", null));
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    @Test
    void correctCredentialsLogTheUserIn() {
        User user = auth.login("dev", "secret-pass");
        assertEquals("dev", user.getUsername());
        assertEquals(Role.DEVELOPER, user.getRole());
        assertEquals("dev", auth.requireCurrentUser().getUsername());
    }

    @Test
    void surroundingSpacesInTheUsernameAreIgnored() {
        assertEquals("dev", auth.login("  dev ", "secret-pass").getUsername());
    }

    @Test
    void aWrongPasswordIsRejected() {
        assertThrows(AuthenticationException.class, () -> auth.login("dev", "wrong-pass"));
        assertTrue(auth.currentUser().isEmpty());
    }

    @Test
    void unknownUsersGetTheSameFailureAsWrongPasswords() {
        AuthenticationException unknown = assertThrows(AuthenticationException.class,
                () -> auth.login("nobody", "secret-pass"));
        AuthenticationException wrong = assertThrows(AuthenticationException.class,
                () -> auth.login("dev", "wrong-pass"));
        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @Test
    void missingInputIsRejected() {
        assertThrows(AuthenticationException.class, () -> auth.login(null, "secret-pass"));
        assertThrows(AuthenticationException.class, () -> auth.login("dev", null));
    }

    @Test
    void inactiveUsersCannotLogIn() {
        fixture.tx.run(() -> fixture.users.findByUsername("dev").orElseThrow().setActive(false));
        assertThrows(AuthenticationException.class, () -> auth.login("dev", "secret-pass"));
    }

    @Test
    void logoutForgetsTheUser() {
        auth.login("dev", "secret-pass");
        auth.logout();
        assertTrue(auth.currentUser().isEmpty());
        assertThrows(IllegalStateException.class, auth::requireCurrentUser);
    }
}