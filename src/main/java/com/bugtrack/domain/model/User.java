package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * A person who uses BugTrack. The concrete role is given by the subclass
 * ({@link Administrator}, {@link Developer} or {@link QATester}); all roles share the
 * {@code users} table and are told apart by its {@code role} column.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class User {

    /** Actions every role may perform. */
    private static final Set<Action> COMMON_ACTIONS = EnumSet.of(
            Action.VIEW_BUGS, Action.SEARCH_BUGS, Action.ADD_COMMENT,
            Action.VIEW_NOTIFICATIONS, Action.SAVE_SETTINGS);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "email", length = 100)
    private String email;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Required by Hibernate. */
    protected User() {
    }

    /**
     * Creates an active user.
     *
     * @param username     unique login name, not blank
     * @param passwordHash the already hashed password, not blank
     * @param fullName     the display name, not blank
     * @param email        optional e-mail address
     */
    protected User(String username, String passwordHash, String fullName, String email) {
        this.username = requireText(username, "username");
        this.passwordHash = requireText(passwordHash, "passwordHash");
        this.fullName = requireText(fullName, "fullName");
        this.email = email;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /**
     * Returns the role of this user.
     *
     * @return the role
     */
    public abstract Role getRole();

    /**
     * Returns the actions that only this role has, on top of the common ones.
     *
     * @return the role-specific actions
     */
    protected abstract Set<Action> roleActions();

    /**
     * Tells whether this user's role allows the given action.
     *
     * @param action the action to check
     * @return {@code true} if the action is allowed
     */
    public boolean canPerform(Action action) {
        return COMMON_ACTIONS.contains(action) || roleActions().contains(action);
    }

    /** {@return the database id, or {@code null} before the user is saved} */
    public Integer getUserId() {
        return userId;
    }

    /** {@return the unique login name} */
    public String getUsername() {
        return username;
    }

    /** {@return the stored password hash} */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * Replaces the stored password hash.
     *
     * @param passwordHash the new hash, not blank
     */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = requireText(passwordHash, "passwordHash");
    }

    /** {@return the display name} */
    public String getFullName() {
        return fullName;
    }

    /**
     * Changes the display name.
     *
     * @param fullName the new name, not blank
     */
    public void setFullName(String fullName) {
        this.fullName = requireText(fullName, "fullName");
    }

    /** {@return the e-mail address, possibly {@code null}} */
    public String getEmail() {
        return email;
    }

    /**
     * Changes the e-mail address.
     *
     * @param email the new address, may be {@code null}
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /** {@return whether the account may log in} */
    public boolean isActive() {
        return active;
    }

    /**
     * Enables or disables the account.
     *
     * @param active {@code true} to allow login
     */
    public void setActive(boolean active) {
        this.active = active;
    }

    /** {@return when the account was created} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof User)) {
            return false;
        }
        User that = (User) other;
        return getUserId() != null && getUserId().equals(that.getUserId());
    }

    @Override
    public int hashCode() {
        return User.class.hashCode();
    }

    @Override
    public String toString() {
        return getRole() + ":" + getUsername();
    }
}