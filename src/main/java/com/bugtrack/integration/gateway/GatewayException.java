package com.bugtrack.integration.gateway;

/**
 * Thrown when the external tracker cannot be reached or refuses a request. The
 * {@linkplain #isRetryable() retryable} flag tells the sync whether to queue the update again.
 */
public class GatewayException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final boolean retryable;

    /**
     * Creates an exception.
     *
     * @param message   what went wrong (never include the token)
     * @param retryable {@code true} for temporary problems such as network errors or rate limits
     */
    public GatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    /**
     * Creates an exception with a cause.
     *
     * @param message   what went wrong (never include the token)
     * @param retryable {@code true} for temporary problems such as network errors or rate limits
     * @param cause     the underlying error
     */
    public GatewayException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    /** {@return whether trying again later may succeed} */
    public boolean isRetryable() {
        return retryable;
    }
}