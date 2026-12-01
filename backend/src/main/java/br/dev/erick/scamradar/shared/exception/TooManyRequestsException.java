package br.dev.erick.scamradar.shared.exception;

/** Rate limit hit (429 with Retry-After). The message is in pt-BR. */
public class TooManyRequestsException extends UserFacingException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
