package com.bugtrack.controller.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.auth.AuthenticationException;
import org.junit.jupiter.api.Test;

class DialogsTest {

    @Test
    void knownServiceErrorsShowTheirOwnMessage() {
        assertEquals("Bug not found: 5", Dialogs.messageFor(new NotFoundException("Bug not found: 5")));
        assertEquals("Wrong password", Dialogs.messageFor(new AuthenticationException("Wrong password")));
        assertEquals("Title is required", Dialogs.messageFor(new IllegalArgumentException("Title is required")));
    }

    @Test
    void unknownErrorsAreHiddenBehindAGenericMessage() {
        String message = Dialogs.messageFor(new NullPointerException("secret internal detail"));

        assertEquals("Something went wrong. Please try again.", message);
        assertFalse(message.contains("secret"));
    }
}