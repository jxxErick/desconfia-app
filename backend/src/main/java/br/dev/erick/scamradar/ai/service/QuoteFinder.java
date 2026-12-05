package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.analysis.spi.Span;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Finds the AI's excerpt in the text, so the screen can highlight it. An excerpt that is not in the text is an
 * invention, and the sign that came with it is dropped (anti-hallucination, docs/02-design.md §9).
 */
public final class QuoteFinder {

    static final int MIN_LENGTH = 3;
    static final int MAX_LENGTH = 300;

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final String QUOTE_MARKS = "\"'“”‘’«»";

    private QuoteFinder() {}

    public static Optional<Span> find(String text, @Nullable String quote) {
        if (quote == null) {
            return Optional.empty();
        }
        String excerpt = trim(quote);
        if (excerpt.length() < MIN_LENGTH || excerpt.length() > MAX_LENGTH) {
            return Optional.empty();
        }
        int at = text.indexOf(excerpt);
        if (at >= 0) {
            return Optional.of(new Span(at, at + excerpt.length()));
        }
        return loosely(text, excerpt);
    }

    /** The same words with any spacing and any case: the AI may join two lines or change a capital letter. */
    private static Optional<Span> loosely(String text, String excerpt) {
        String words = Arrays.stream(SPACES.split(excerpt)).map(Pattern::quote).collect(Collectors.joining("\\s+"));
        Matcher found = Pattern.compile(words, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                .matcher(text);
        return found.find() ? Optional.of(new Span(found.start(), found.end())) : Optional.empty();
    }

    /** Without the quote marks around it or the "..." of an excerpt cut short: what is left must be in the text. */
    private static String trim(String quote) {
        String excerpt = quote.strip();
        int start = 0;
        int end = excerpt.length();
        while (start < end && QUOTE_MARKS.indexOf(excerpt.charAt(start)) >= 0) {
            start++;
        }
        while (end > start && QUOTE_MARKS.indexOf(excerpt.charAt(end - 1)) >= 0) {
            end--;
        }
        excerpt = excerpt.substring(start, end);
        while (excerpt.endsWith("…") || excerpt.endsWith("...")) {
            excerpt = excerpt.substring(0, excerpt.length() - (excerpt.endsWith("…") ? 1 : 3));
        }
        while (excerpt.startsWith("…") || excerpt.startsWith("...")) {
            excerpt = excerpt.substring(excerpt.startsWith("…") ? 1 : 3);
        }
        return excerpt.strip();
    }
}
