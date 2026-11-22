package com.bugtrack.integration.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RepositoryRefTest {

    @Test
    void textFormNeverContainsTheToken() {
        RepositoryRef repo = new RepositoryRef("SCD-5B-9A", "G08-P", "ghp_secret");
        assertEquals("SCD-5B-9A/G08-P", repo.toString());
        assertFalse(repo.toString().contains("ghp_secret"));
        assertEquals("SCD-5B-9A/G08-P", repo.fullName());
    }

    @Test
    void ownerNameAndTokenAreRequired() {
        assertThrows(IllegalArgumentException.class, () -> new RepositoryRef(" ", "repo", "token"));
        assertThrows(IllegalArgumentException.class, () -> new RepositoryRef("owner", null, "token"));
        assertThrows(IllegalArgumentException.class, () -> new RepositoryRef("owner", "repo", null));
    }

    @Test
    void retryableFlagIsKept() {
        assertTrue(new GatewayException("rate limited", true).isRetryable());
        assertFalse(new GatewayException("bad token", false, new RuntimeException()).isRetryable());
    }
}