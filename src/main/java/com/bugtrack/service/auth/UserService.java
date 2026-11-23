package com.bugtrack.service.auth;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import com.bugtrack.util.PasswordHasher;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Manages user accounts and roles (FR-2, FR-3). Managers create accounts, change roles, switch
 * accounts on and off and reset passwords; every user can edit their own profile and password.
 */
public class UserService {

    /** Shortest allowed password. */
    public static final int MIN_PASSWORD_LENGTH = 8;

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");

    private final TransactionManager transactions;
    private final UserRepository users;
    private final BugRepository bugs;
    private final PasswordHasher hasher;

    /**
     * Creates the service.
     *
     * @param transactions the transaction manager
     * @param users        the user repository
     * @param bugs         the bug repository, used to protect developers who have open bugs
     * @param hasher       the password hasher
     */
    public UserService(TransactionManager transactions, UserRepository users,
                       BugRepository bugs, PasswordHasher hasher) {
        this.transactions = transactions;
        this.users = users;
        this.bugs = bugs;
        this.hasher = hasher;
    }

    /**
     * Creates an account.
     *
     * @param actor    the manager creating the account
     * @param username the login name: 3 to 50 letters, digits, dots, dashes or underscores
     * @param password the plain-text password, at least {@value #MIN_PASSWORD_LENGTH} characters
     * @param fullName the display name
     * @param email    optional e-mail address
     * @param role     the role of the new user
     * @return the new user
     * @throws DuplicateException if the username is taken
     */
    public User createUser(User actor, String username, String password, String fullName,
                           String email, Role role) {
        Permissions.require(actor, Action.MANAGE_USERS);
        return transactions.execute(() -> create(username, password, fullName, email, role));
    }

    /**
     * Creates the first administrator, but only while no users exist yet. The application calls
     * this on start-up so that someone can log in the first time.
     *
     * @param username the login name
     * @param password the plain-text password
     * @param fullName the display name
     * @return {@code true} if the administrator was created, {@code false} if users already exist
     */
    public boolean createInitialAdminIfNoUsers(String username, String password, String fullName) {
        return transactions.execute(() -> {
            if (!users.findAll().isEmpty()) {
                return false;
            }
            create(username, password, fullName, null, Role.ADMIN);
            return true;
        });
    }

    /**
     * Changes the name and e-mail of a user. Users can edit themselves; managers can edit anyone.
     *
     * @param actor    the user making the change
     * @param userId   the user to change
     * @param fullName the new display name
     * @param email    the new e-mail address, may be {@code null}
     * @return the changed user
     * @throws NotFoundException if the user does not exist
     */
    public User updateProfile(User actor, int userId, String fullName, String email) {
        Permissions.requireLoggedIn(actor);
        if (!isSameUser(actor, userId)) {
            Permissions.require(actor, Action.MANAGE_USERS);
        }
        return transactions.execute(() -> {
            User user = find(userId);
            user.setFullName(fullName);
            user.setEmail(email);
            return user;
        });
    }

    /**
     * Changes the role of a user.
     *
     * @param actor   the manager making the change
     * @param userId  the user to change
     * @param newRole the new role
     * @return the user with the new role
     * @throws IllegalArgumentException if the manager tries to change their own role
     * @throws IllegalStateException    if a developer still has open bugs assigned
     * @throws NotFoundException        if the user does not exist
     */
    public User changeRole(User actor, int userId, Role newRole) {
        Permissions.require(actor, Action.MANAGE_USERS);
        if (newRole == null) {
            throw new IllegalArgumentException("role is required");
        }
        if (isSameUser(actor, userId)) {
            throw new IllegalArgumentException("You cannot change your own role");
        }
        return transactions.execute(() -> {
            User current = find(userId);
            if (current.getRole() != newRole) {
                if (current.getRole() == Role.DEVELOPER && hasOpenBugs(userId)) {
                    throw new IllegalStateException(
                            "Reassign the open bugs of " + current.getFullName() + " before changing the role");
                }
                users.changeRole(userId, newRole);
            }
            return find(userId);
        });
    }

    /**
     * Switches an account on or off. Inactive users cannot log in.
     *
     * @param actor  the manager making the change
     * @param userId the user to change
     * @param active {@code true} to allow login
     * @return the changed user
     * @throws IllegalArgumentException if the manager tries to deactivate their own account
     * @throws NotFoundException        if the user does not exist
     */
    public User setActive(User actor, int userId, boolean active) {
        Permissions.require(actor, Action.MANAGE_USERS);
        if (!active && isSameUser(actor, userId)) {
            throw new IllegalArgumentException("You cannot deactivate your own account");
        }
        return transactions.execute(() -> {
            User user = find(userId);
            user.setActive(active);
            return user;
        });
    }

    /**
     * Sets a new password for a user without knowing the old one.
     *
     * @param actor       the manager resetting the password
     * @param userId      the user whose password is reset
     * @param newPassword the new plain-text password
     * @throws NotFoundException if the user does not exist
     */
    public void resetPassword(User actor, int userId, String newPassword) {
        Permissions.require(actor, Action.MANAGE_USERS);
        requirePassword(newPassword);
        transactions.run(() -> find(userId).setPasswordHash(hasher.hash(newPassword)));
    }

    /**
     * Lets a user change their own password.
     *
     * @param actor       the user changing their password
     * @param oldPassword the current password
     * @param newPassword the new password
     * @throws AuthenticationException if the current password is wrong
     */
    public void changeOwnPassword(User actor, String oldPassword, String newPassword) {
        Permissions.requireLoggedIn(actor);
        requirePassword(newPassword);
        transactions.run(() -> {
            User user = find(actor.getUserId());
            if (!hasher.verify(oldPassword, user.getPasswordHash())) {
                throw new AuthenticationException("The current password is wrong");
            }
            user.setPasswordHash(hasher.hash(newPassword));
        });
    }

    /**
     * Lists all accounts.
     *
     * @param actor the manager asking
     * @return all users, ordered by name
     */
    public List<User> listAll(User actor) {
        Permissions.require(actor, Action.MANAGE_USERS);
        return transactions.execute(users::findAll);
    }

    /**
     * Lists the users with a role, for example the developers a bug can be assigned to.
     *
     * @param role the role
     * @return the users with that role, ordered by name
     */
    public List<User> listByRole(Role role) {
        return transactions.execute(() -> users.findByRole(role));
    }

    private User create(String username, String password, String fullName, String email, Role role) {
        if (role == null) {
            throw new IllegalArgumentException("role is required");
        }
        String name = username == null ? "" : username.trim();
        if (!USERNAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Username must be 3 to 50 letters, digits, dots, dashes or underscores");
        }
        requirePassword(password);
        if (users.existsByUsername(name)) {
            throw new DuplicateException("Username already taken: " + name);
        }
        String hash = hasher.hash(password);
        User user = switch (role) {
            case ADMIN -> new Administrator(name, hash, fullName, email);
            case DEVELOPER -> new Developer(name, hash, fullName, email);
            case QA -> new QATester(name, hash, fullName, email);
        };
        return users.save(user);
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }

    private User find(int userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User not found: " + userId));
    }

    private boolean hasOpenBugs(int userId) {
        return bugs.findByAssignee(userId).stream().anyMatch(bug -> bug.isOpen());
    }

    private static boolean isSameUser(User actor, int userId) {
        return actor.getUserId() != null && actor.getUserId() == userId;
    }
}