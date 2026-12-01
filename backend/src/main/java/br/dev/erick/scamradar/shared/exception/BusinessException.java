package br.dev.erick.scamradar.shared.exception;

/** A business rule said no (422). The message is shown to the user, in pt-BR. */
public class BusinessException extends UserFacingException {

    public BusinessException(String message) {
        super(message);
    }
}
