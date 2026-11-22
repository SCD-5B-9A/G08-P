package com.bugtrack.service;

/**
 * Thrown when something that must be unique, such as a username or a project name, already exists.
 */
public class DuplicateException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what already exists
     */
    public DuplicateException(String message) {
        super(message);
    }
}