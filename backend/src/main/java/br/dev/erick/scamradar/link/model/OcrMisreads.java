package br.dev.erick.scamradar.link.model;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shapes OCR mixes up in addresses read from prints: "itau" comes out as "ltau", "com" as "corn", "0" as "o" (RF05).
 * Used so an official address with a misread letter is not taken for an imitation.
 */
public final class OcrMisreads {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private OcrMisreads() {}

    /** One spelling for the shapes OCR confuses: "ltau.corn.br" and "itau.com.br" give the same. */
    public static String canonical(String host) {
        String plain = MARKS.matcher(Normalizer.normalize(host, Normalizer.Form.NFD))
                .replaceAll("")
                .toLowerCase(Locale.ROOT)
                .replace("rn", "m")
                .replace("vv", "w")
                .replace("cl", "d");
        var shape = new StringBuilder(plain.length());
        for (char letter : plain.toCharArray()) {
            shape.append(
                    switch (letter) {
                        case 'i', '1', '|', '!' -> 'l';
                        case '0' -> 'o';
                        case '5' -> 's';
                        default -> letter;
                    });
        }
        return shape.toString();
    }
}
