package com.bugtrack.repository;

import java.util.Optional;

/**
 * Looks up login data with a parameterized query (NFR-3).
 */
public interface LoginRepository {

    /**
     * Finds the credentials of an active user.
     *
     * @param username the login name
     * @return the credentials, or empty if the user is unknown or deactivated
     */
    Optional<Credentials> findActiveCredentials(String username);
}