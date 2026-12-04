package br.dev.erick.scamradar.analysis.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * The files the app accepts (RF02), recognized by their first bytes, never by the name or the type the browser claims
 * (RNF04): a ".png" that is really something else is refused.
 */
public enum FileType {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp"),
    PDF("application/pdf", "pdf");

    private static final byte[] JPEG_START = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_START = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MARK = {'W', 'E', 'B', 'P'};
    private static final byte[] PDF_MARK = {'%', 'P', 'D', 'F', '-'};
    private static final int WEBP_MARK_AT = 8;
    // readers accept "%PDF-" anywhere in the first kilobyte
    private static final int PDF_SEARCH = 1024;

    private final String mediaType;
    private final String extension;

    FileType(String mediaType, String extension) {
        this.mediaType = mediaType;
        this.extension = extension;
    }

    public String mediaType() {
        return mediaType;
    }

    public String extension() {
        return extension;
    }

    public boolean isImage() {
        return this != PDF;
    }

    public static Optional<FileType> sniff(byte[] bytes) {
        if (startsWith(bytes, JPEG_START, 0)) {
            return Optional.of(JPEG);
        }
        if (startsWith(bytes, PNG_START, 0)) {
            return Optional.of(PNG);
        }
        if (startsWith(bytes, RIFF, 0) && startsWith(bytes, WEBP_MARK, WEBP_MARK_AT)) {
            return Optional.of(WEBP);
        }
        int searchEnd = Math.min(bytes.length, PDF_SEARCH) - PDF_MARK.length;
        for (int offset = 0; offset <= searchEnd; offset++) {
            if (startsWith(bytes, PDF_MARK, offset)) {
                return Optional.of(PDF);
            }
        }
        return Optional.empty();
    }

    public static Optional<FileType> ofMediaType(String mediaType) {
        return Arrays.stream(values())
                .filter(type -> type.mediaType.equals(mediaType))
                .findFirst();
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix, int offset) {
        if (bytes.length < offset + prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
