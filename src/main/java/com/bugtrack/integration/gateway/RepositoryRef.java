package com.bugtrack.integration.gateway;

/**
 * Identifies a repository together with the (decrypted) access token used to reach it.
 * The text form deliberately leaves out the token so it can never reach a log (NFR-2).
 *
 * @param owner the user or organization that owns the repository
 * @param name  the repository name
 * @param token the access token
 */
public record RepositoryRef(String owner, String name, String token) {

    /** Checks that all parts are present. */
    public RepositoryRef {
        if (owner == null || owner.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("owner and name are required");
        }
        if (token == null) {
            throw new IllegalArgumentException("token is required");
        }
    }

    /** {@return the repository as {@code owner/name}} */
    public String fullName() {
        return owner + "/" + name;
    }

    @Override
    public String toString() {
        return fullName();
    }
}