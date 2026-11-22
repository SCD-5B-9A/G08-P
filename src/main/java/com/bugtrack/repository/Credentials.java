package com.bugtrack.repository;

/**
 * What the login check needs about a user: the id and the stored password hash. The text form
 * leaves out the hash so it can never reach a log.
 *
 * @param userId       the user id
 * @param passwordHash the stored password hash
 */
public record Credentials(int userId, String passwordHash) {

    @Override
    public String toString() {
        return "Credentials[userId=" + userId + "]";
    }
}