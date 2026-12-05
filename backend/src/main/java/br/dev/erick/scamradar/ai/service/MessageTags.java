package br.dev.erick.scamradar.ai.service;

import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * The message goes to the AI as data between two tags with a random name. A message can't know the name in advance,
 * so it can't close the tag early and pass its own text off as instructions (prompt injection, T6.4).
 */
public final class MessageTags {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int NAME_BYTES = 6;

    private final String name;

    private MessageTags(String name) {
        this.name = name;
    }

    public static MessageTags random() {
        byte[] bytes = new byte[NAME_BYTES];
        RANDOM.nextBytes(bytes);
        return new MessageTags("message_" + HexFormat.of().formatHex(bytes));
    }

    public String open() {
        return "<" + name + ">";
    }

    public String close() {
        return "</" + name + ">";
    }

    /** The text between the tags, each on a line of its own. */
    public String wrap(String text) {
        return open() + "\n" + text + "\n" + close();
    }
}
