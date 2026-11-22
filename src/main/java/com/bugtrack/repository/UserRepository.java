package com.bugtrack.repository;

import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import java.util.List;
import java.util.Optional;

/**
 * Stores and finds users.
 */
public interface UserRepository {

    /**
     * Saves a new user or updates an existing one.
     *
     * @param user the user to save
     * @return the saved user
     */
    User save(User user);

    /**
     * Finds a user by id.
     *
     * @param id the user id
     * @return the user, if present
     */
    Optional<User> findById(int id);

    /**
     * Finds a user by login name.
     *
     * @param username the login name
     * @return the user, if present
     */
    Optional<User> findByUsername(String username);

    /**
     * Tells whether a login name is already taken.
     *
     * @param username the login name
     * @return {@code true} if a user has it
     */
    boolean existsByUsername(String username);

    /** {@return all users, ordered by full name} */
    List<User> findAll();

    /**
     * Finds all users with a role.
     *
     * @param role the role
     * @return the matching users, ordered by full name
     */
    List<User> findByRole(Role role);
}