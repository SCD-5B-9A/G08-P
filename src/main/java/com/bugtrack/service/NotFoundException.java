package com.bugtrack.service;

/**
 * Thrown when something a caller asked for does not exist.
 */
public class NotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what was not found
     */
    public NotFoundException(String message) {
        super(message);
    }
}