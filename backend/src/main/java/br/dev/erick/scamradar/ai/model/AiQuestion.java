package br.dev.erick.scamradar.ai.model;

/**
 * One question to Claude.
 *
 * @param system the instructions (fixed text, never the message)
 * @param schema the JSON schema the answer must follow
 * @param message what is asked, with the message as data between tags
 * @param effort how hard the model thinks: more is slower
 */
public record AiQuestion(String system, String schema, String message, AiEffort effort) {}
