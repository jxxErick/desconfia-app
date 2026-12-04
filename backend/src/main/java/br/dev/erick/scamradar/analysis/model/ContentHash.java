package br.dev.erick.scamradar.analysis.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** SHA-256 of what was sent: the text plus the hash of each file, in order (docs/02-design.md §15). */
public final class ContentHash {

    private ContentHash() {}

    public static String of(String text, List<StoredFile> files) {
        var content = new StringBuilder(text);
        files.forEach(file -> content.append('\n').append(file.sha256()));
        return sha256(content.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
