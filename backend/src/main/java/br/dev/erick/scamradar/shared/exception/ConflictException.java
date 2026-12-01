package br.dev.erick.scamradar.shared.exception;

/** The request clashes with the current state (409). The message is in pt-BR. */
public class ConflictException extends UserFacingException {

    public ConflictException(String message) {
        super(message);
    }
}
