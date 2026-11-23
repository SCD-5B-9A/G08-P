package com.bugtrack.service.auth;

import com.bugtrack.domain.model.User;
import com.bugtrack.repository.Credentials;
import com.bugtrack.repository.LoginRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import com.bugtrack.util.PasswordHasher;
import java.util.Optional;

/**
 * Logs users in and out and remembers who is logged in (FR-1). Passwords are checked against
 * their salted hash; the screens and actions available then depend on the user's role.
 */
public class AuthService {

    private final TransactionManager transactions;
    private final LoginRepository logins;
    private final UserRepository users;
    private final PasswordHasher hasher;
    private final String decoyHash;
    private volatile User currentUser;

    /**
     * Creates the service.
     *
     * @param transactions the transaction manager
     * @param logins       the repository that finds login credentials
     * @param users        the user repository
     * @param hasher       the password hasher
     */
    public AuthService(TransactionManager transactions, LoginRepository logins,
                       UserRepository users, PasswordHasher hasher) {
        this.transactions = transactions;
        this.logins = logins;
        this.users = users;
        this.hasher = hasher;
        // Checked when the username is unknown, so both failures take about the same time.
        this.decoyHash = hasher.hash("decoy-password");
    }

    /**
     * Logs a user in and makes them the current user.
     *
     * @param username the login name
     * @param password the plain-text password
     * @return the logged-in user
     * @throws AuthenticationException if the username or password is wrong or the account is inactive
     */
    public User login(String username, String password) {
        User user = transactions.execute(() -> authenticate(username, password));
        this.currentUser = user;
        return user;
    }

    private User authenticate(String username, String password) {
        Optional<Credentials> found = logins.findActiveCredentials(username == null ? null : username.trim());
        String storedHash = found.map(Credentials::passwordHash).orElse(decoyHash);
        boolean passwordMatches = hasher.verify(password, storedHash);
        if (found.isEmpty() || !passwordMatches) {
            throw new AuthenticationException();
        }
        return users.findById(found.get().userId()).orElseThrow(AuthenticationException::new);
    }

    /** Logs the current user out. */
    public void logout() {
        this.currentUser = null;
    }

    /** {@return the logged-in user, or empty if nobody is logged in} */
    public Optional<User> currentUser() {
        return Optional.ofNullable(currentUser);
    }

    /**
     * Returns the logged-in user.
     *
     * @return the logged-in user
     * @throws IllegalStateException if nobody is logged in
     */
    public User requireCurrentUser() {
        User user = currentUser;
        if (user == null) {
            throw new IllegalStateException("Nobody is logged in");
        }
        return user;
    }
}