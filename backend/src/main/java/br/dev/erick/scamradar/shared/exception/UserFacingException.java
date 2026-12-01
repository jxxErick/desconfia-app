package br.dev.erick.scamradar.shared.exception;

/** Base for errors whose message is shown to the user as is (pt-BR). */
public abstract class UserFacingException extends RuntimeException {

    private final String userMessage;

    protected UserFacingException(String userMessage) {
        super(userMessage);
        this.userMessage = userMessage;
    }

    public String userMessage() {
        return userMessage;
    }
}
