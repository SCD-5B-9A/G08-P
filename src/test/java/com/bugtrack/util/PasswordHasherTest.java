package com.bugtrack.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashIsNotThePlainPassword() {
        assertNotEquals("secret123", hasher.hash("secret123"));
    }

    @Test
    void correctPasswordVerifies() {
        String stored = hasher.hash("secret123");
        assertTrue(hasher.verify("secret123", stored));
    }

    @Test
    void wrongPasswordIsRejected() {
        String stored = hasher.hash("secret123");
        assertFalse(hasher.verify("secret124", stored));
    }

    @Test
    void samePasswordGetsDifferentHashesBecauseOfSalt() {
        assertNotEquals(hasher.hash("secret123"), hasher.hash("secret123"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "garbage", "1:2", "abc:def:ghi", "1:2:3:4"})
    void malformedStoredHashIsRejected(String stored) {
        assertFalse(hasher.verify("secret123", stored));
    }

    @Test
    void nullInputsAreHandled() {
        String stored = hasher.hash("secret123");
        assertFalse(hasher.verify(null, stored));
        assertFalse(hasher.verify("secret123", null));
        assertThrows(NullPointerException.class, () -> hasher.hash(null));
    }
}