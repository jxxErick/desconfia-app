package br.dev.erick.scamradar.shared.text;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Folds text for matching: lowercase, no accents, no invisible characters, single spaces. Never used for display.
 * The offsets of the folded text point back to the original, so a match can be highlighted where the user sees it.
 */
public final class TextNormalizer {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

    private TextNormalizer() {}

    public static String normalize(String text) {
        return normalizeWithOffsets(text).value();
    }

    public static NormalizedText normalizeWithOffsets(String text) {
        var folded = new StringBuilder(text.length());
        var offsets = new OffsetList(text.length());
        int pendingSpaceAt = -1;
        int index = 0;
        while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            int width = Character.charCount(codePoint);
            if (isInvisible(codePoint)) {
                index += width;
                continue;
            }
            if (isSpace(codePoint)) {
                if (!folded.isEmpty() && pendingSpaceAt < 0) {
                    pendingSpaceAt = index;
                }
                index += width;
                continue;
            }
            if (pendingSpaceAt >= 0) {
                folded.append(' ');
                offsets.add(pendingSpaceAt);
                pendingSpaceAt = -1;
            }
            String piece = fold(codePoint);
            for (int i = 0; i < piece.length(); i++) {
                folded.append(piece.charAt(i));
                offsets.add(index);
            }
            index += width;
        }
        return new NormalizedText(text, folded.toString(), offsets.toArray());
    }

    private static String fold(int codePoint) {
        if (codePoint < 0x80) {
            return String.valueOf((char) Character.toLowerCase(codePoint));
        }
        String decomposed = Normalizer.normalize(Character.toString(codePoint), Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    }

    // zero-width spaces and joiners, soft hyphen, BOM: used to dodge filters ("p​ix")
    private static boolean isInvisible(int codePoint) {
        return Character.getType(codePoint) == Character.FORMAT;
    }

    private static boolean isSpace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }

    private static final class OffsetList {

        private int[] values;
        private int size;

        OffsetList(int capacity) {
            this.values = new int[Math.max(capacity, 8)];
        }

        void add(int value) {
            if (size == values.length) {
                values = Arrays.copyOf(values, size * 2);
            }
            values[size++] = value;
        }

        int[] toArray() {
            return Arrays.copyOf(values, size);
        }
    }
}
