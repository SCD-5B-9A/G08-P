package com.bugtrack.service.auth;

/**
 * Thrown when a login or password check fails. The default message is the same for an unknown
 * user and a wrong password, so it does not reveal which usernames exist.
 */
public class AuthenticationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Creates the exception with the standard login failure message. */
    public AuthenticationException() {
        super("Invalid username or password");
    }

    /**
     * Creates the exception with a custom message.
     *
     * @param message why authentication failed
     */
    public AuthenticationException(String message) {
        super(message);
    }
}