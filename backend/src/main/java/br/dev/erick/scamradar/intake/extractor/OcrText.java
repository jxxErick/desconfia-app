package br.dev.erick.scamradar.intake.extractor;

import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OCR output made tidy: no page breaks or runs of spaces, and no accents inside addresses. The Portuguese model
 * likes to read "itau.com.br" as "itaú.com.br", which would look like a disguised address.
 */
final class OcrText {

    // a word with a dot between letters: "itaú.com.br", "www.nubank.com.br/x" (not "você." at the end of a sentence)
    private static final Pattern ADDRESS = Pattern.compile("\\S*\\p{L}\\.\\p{L}\\S*");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private OcrText() {}

    static String tidy(String read) {
        String text = PdfPages.tidy(read.replace('\f', '\n'));
        return ADDRESS.matcher(text).replaceAll(address -> Matcher.quoteReplacement(withoutAccents(address.group())));
    }

    private static String withoutAccents(String word) {
        return MARKS.matcher(Normalizer.normalize(word, Normalizer.Form.NFD)).replaceAll("");
    }
}
