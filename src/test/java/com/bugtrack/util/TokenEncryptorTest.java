package com.bugtrack.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class TokenEncryptorTest {

    private final TokenEncryptor encryptor = new TokenEncryptor("unit-test-secret");

    @Test
    void decryptReturnsTheOriginalToken() {
        String encrypted = encryptor.encrypt("ghp_exampleToken123");
        assertEquals("ghp_exampleToken123", encryptor.decrypt(encrypted));
    }

    @Test
    void encryptedValueDiffersFromPlainText() {
        assertNotEquals("ghp_exampleToken123", encryptor.encrypt("ghp_exampleToken123"));
    }

    @Test
    void sameTokenEncryptsDifferentlyEachTime() {
        assertNotEquals(encryptor.encrypt("token"), encryptor.encrypt("token"));
    }

    @Test
    void wrongSecretCannotDecrypt() {
        String encrypted = encryptor.encrypt("token");
        TokenEncryptor other = new TokenEncryptor("a-different-secret");
        assertThrows(IllegalStateException.class, () -> other.decrypt(encrypted));
    }

    @Test
    void tamperedValueIsRejected() {
        byte[] raw = Base64.getDecoder().decode(encryptor.encrypt("token"));
        raw[raw.length - 1] ^= 1;
        String tampered = Base64.getEncoder().encodeToString(raw);
        assertThrows(IllegalStateException.class, () -> encryptor.decrypt(tampered));
    }

    @Test
    void garbageInputIsRejected() {
        assertThrows(IllegalStateException.class, () -> encryptor.decrypt("not base64 !!"));
        assertThrows(IllegalStateException.class, () -> encryptor.decrypt("AAAA"));
    }

    @Test
    void blankSecretIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TokenEncryptor("  "));
        assertThrows(IllegalArgumentException.class, () -> new TokenEncryptor(null));
    }
}