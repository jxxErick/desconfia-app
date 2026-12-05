package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Token;
import br.dev.erick.scamradar.analysis.spi.Tokenizer;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hides what identifies people before the text leaves home (RNF01): CPF, CNPJ, account and card numbers, boleto lines
 * (any run of 11 or more digits), phones, the name part of e-mails and Pix copy-and-paste codes, which carry a name and
 * a city. The fixed rules already check all of those; the AI reads the story around them, and "+•• •••• ••••••" or
 * "•••••@gmail.com" still tell it there is a phone or an e-mail. Links and amounts stay: they are the story. Each
 * hidden character becomes •, so the text keeps its length and an excerpt the AI quotes points to the same place in
 * the original.
 */
public final class SensitiveData {

    public static final char HIDDEN = '•';

    // a Pix copy-and-paste code (BR Code) starts with 000201 and ends with the CRC field, 6304 and 4 hex digits
    private static final Pattern PIX_CODE = Pattern.compile("000201[^\\r\\n]*6304[0-9A-Fa-f]{4}");

    private SensitiveData() {}

    public static String mask(String text) {
        char[] chars = text.toCharArray();
        for (Token token : Tokenizer.tokenize(text)) {
            switch (token.kind()) {
                case DIGITS, PHONE -> hideDigits(chars, token.span());
                case EMAIL -> hideMailbox(chars, token.span());
                case URL, MONEY -> {}
            }
        }
        Matcher pix = PIX_CODE.matcher(text);
        while (pix.find()) {
            Arrays.fill(chars, pix.start(), pix.end(), HIDDEN);
        }
        return new String(chars);
    }

    private static void hideDigits(char[] chars, Span span) {
        for (int i = span.start(); i < span.end(); i++) {
            if (Character.isDigit(chars[i])) {
                chars[i] = HIDDEN;
            }
        }
    }

    /** The part before the @. The domain stays: it tells the bank from an impostor. */
    private static void hideMailbox(char[] chars, Span span) {
        for (int i = span.start(); i < span.end() && chars[i] != '@'; i++) {
            chars[i] = HIDDEN;
        }
    }
}
