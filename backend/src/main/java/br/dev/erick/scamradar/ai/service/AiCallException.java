package br.dev.erick.scamradar.ai.service;

/**
 * A call to the AI that gave nothing usable. The pipeline treats it like any failed check: "not checked" for the
 * detector, the text template for the explanation. The message is pt-BR and never carries the analyzed text.
 */
public class AiCallException extends RuntimeException {

    public AiCallException(String message) {
        super(message);
    }
}
