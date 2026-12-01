package br.dev.erick.scamradar.shared.exception;

/** Missing (or not visible to the current user) resource (404). The message is in pt-BR. */
public class NotFoundException extends UserFacingException {

    public NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException of(String what) {
        return new NotFoundException(what + " não encontrado.");
    }
}
