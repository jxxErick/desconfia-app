package br.dev.erick.scamradar.shared.exception;

/** Missing (or not visible to the current user) resource (404). The message is in pt-BR. */
public class NotFoundException extends UserFacingException {

    public NotFoundException(String message) {
        super(message);
    }

    /** "Não encontramos a análise.": pass the noun with its article, so the sentence agrees in pt-BR. */
    public static NotFoundException of(String theThing) {
        return new NotFoundException("Não encontramos " + theThing + ".");
    }
}
