package br.dev.erick.scamradar.shared.text;

/** Folded text plus, for each folded character, where it came from in the original. */
public final class NormalizedText {

    private final String original;
    private final String value;
    private final int[] offsets;

    NormalizedText(String original, String value, int[] offsets) {
        this.original = original;
        this.value = value;
        this.offsets = offsets;
    }

    public String original() {
        return original;
    }

    /** The folded text (lowercase, no accents, single spaces). */
    public String value() {
        return value;
    }

    /** Where the folded range [start, end) begins in the original text. */
    public int originalStart(int start) {
        return offsets[start];
    }

    /** Where the folded range [start, end) ends (exclusive) in the original text. */
    public int originalEnd(int end) {
        if (end <= 0) {
            return 0;
        }
        int lastSource = offsets[end - 1];
        return lastSource + Character.charCount(original.codePointAt(lastSource));
    }
}
