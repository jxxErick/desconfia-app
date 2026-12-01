package br.dev.erick.scamradar.shared;

/** Signed in, but not allowed (403). The message is in pt-BR. */
public class ForbiddenException extends UserFacingException {

    public ForbiddenException(String message) {
        super(message);
    }
}
