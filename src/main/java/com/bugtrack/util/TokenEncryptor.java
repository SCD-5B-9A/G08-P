package com.bugtrack.util;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts and decrypts secrets such as GitHub access tokens with AES-256-GCM.
 *
 * <p>The key is derived from an application secret, and every encryption uses a
 * fresh random IV. The output is {@code base64(iv + ciphertext)}. GCM also
 * detects tampering, so a modified value fails to decrypt.
 */
public class TokenEncryptor {

    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final String KDF = "PBKDF2WithHmacSHA256";
    private static final byte[] KDF_SALT = "bugtrack-token-key-salt".getBytes(StandardCharsets.UTF_8);
    private static final int KDF_ITERATIONS = 65_536;
    private static final int KEY_BITS = 256;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    /**
     * Creates an encryptor whose key is derived from the given secret.
     *
     * @param secret the application secret; must not be blank
     * @throws IllegalArgumentException if the secret is {@code null} or blank
     */
    public TokenEncryptor(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Encryption secret must not be blank");
        }
        this.key = deriveKey(secret);
    }

    /**
     * Encrypts a plain-text value.
     *
     * @param plainText the value to protect, for example a GitHub token
     * @return the encrypted value as Base64 text
     * @throws IllegalStateException if encryption is unavailable
     */
    public String encrypt(String plainText) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] combined = ByteBuffer.allocate(iv.length + encrypted.length)
                    .put(iv).put(encrypted).array();
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to encrypt value", e);
        }
    }

    /**
     * Decrypts a value produced by {@link #encrypt(String)}.
     *
     * @param cipherText the Base64 text to decrypt
     * @return the original plain text
     * @throws IllegalStateException if the secret is wrong or the data was altered
     */
    public String decrypt(String cipherText) {
        try {
            byte[] combined = Base64.getDecoder().decode(cipherText);
            if (combined.length <= IV_BYTES) {
                throw new IllegalStateException("Encrypted value is too short");
            }
            byte[] iv = Arrays.copyOfRange(combined, 0, IV_BYTES);
            byte[] data = Arrays.copyOfRange(combined, IV_BYTES, combined.length);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Unable to decrypt value: wrong secret or corrupted data", e);
        }
    }

    private static SecretKey deriveKey(String secret) {
        PBEKeySpec spec = new PBEKeySpec(secret.toCharArray(), KDF_SALT, KDF_ITERATIONS, KEY_BITS);
        try {
            byte[] bytes = SecretKeyFactory.getInstance(KDF).generateSecret(spec).getEncoded();
            return new SecretKeySpec(bytes, "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Key derivation is unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }
}