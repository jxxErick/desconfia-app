package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.model.AiQuestion;

/** Asks Claude one question and gets an answer in a fixed format. Tests use a fake: no network, no token. */
public interface AiClient {

    /** Whether a call can be made now: credentials, the guardian's switch and today's limit. */
    boolean ready();

    /**
     * @throws AiCallException when the AI is off, over the limit, slow, or answers out of format
     */
    <T> T ask(AiQuestion question, Class<T> answerType);
}
