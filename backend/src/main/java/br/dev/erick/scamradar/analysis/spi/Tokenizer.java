package br.dev.erick.scamradar.analysis.spi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds links, phones, e-mails, long digit runs and money amounts in a text, keeping where each one is. Plain regex
 * on purpose: fast, deterministic and enough for detectors to start from.
 */
public final class Tokenizer {

    private static final Pattern EMAIL =
            Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern URL = Pattern.compile(
            "(?:https?://|www\\.)[^\\s<>\"']+"
                    + "|\\b(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:com|net|org|br|info|xyz|top|online|site|app"
                    + "|io|ly|me|co|shop|store|live|club|vip|cc|tk|ml|ga|cf|gq|ru|cn|biz|us|link|click|page|dev"
                    + "|icu|buzz|win|bet|pro|tv|gl|gd|is|to|in|cloud|digital|email|life|world)"
                    + "(?::\\d{2,5})?(?:/[^\\s<>\"']*)?",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern PHONE = Pattern.compile("\\+\\d{1,3}[\\s.-]?\\(?\\d{1,4}\\)?(?:[\\s.-]?\\d{2,5}){2,4}"
            + "|\\(?\\b\\d{2}\\)?[\\s.-]?9?\\d{4}[\\s.-]?\\d{4}\\b");

    private static final Pattern DIGITS = Pattern.compile("\\d[\\d.\\s/-]{9,}\\d");

    private static final Pattern MONEY = Pattern.compile(
            "R\\$\\s?\\d{1,3}(?:\\.\\d{3})*(?:,\\d{2})?|R\\$\\s?\\d+(?:,\\d{2})?|\\b\\d+(?:,\\d{2})?\\s?reais\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern NOT_DIGIT = Pattern.compile("\\D");
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.,;:!?)\\]]+$");
    private static final int MIN_DIGITS = 11;
    private static final int MIN_PHONE_DIGITS = 10;

    private Tokenizer() {}

    public static List<Token> tokenize(String text) {
        var tokens = new ArrayList<Token>();
        var taken = new boolean[text.length()];
        collect(EMAIL, TokenKind.EMAIL, text, taken, tokens);
        collect(URL, TokenKind.URL, text, taken, tokens);
        collect(MONEY, TokenKind.MONEY, text, taken, tokens);
        collect(DIGITS, TokenKind.DIGITS, text, taken, tokens);
        collect(PHONE, TokenKind.PHONE, text, taken, tokens);
        tokens.sort(Comparator.comparingInt(token -> token.span().start()));
        return List.copyOf(tokens);
    }

    private static void collect(Pattern pattern, TokenKind kind, String text, boolean[] taken, List<Token> tokens) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            int start = matcher.start();
            int end = start + trimmedLength(kind, matcher.group());
            if (end <= start || overlaps(taken, start, end)) {
                continue;
            }
            String raw = text.substring(start, end);
            String value = normalize(kind, raw);
            if (!acceptable(kind, value)) {
                continue;
            }
            mark(taken, start, end);
            tokens.add(new Token(kind, value, new Span(start, end)));
        }
    }

    private static int trimmedLength(TokenKind kind, String raw) {
        if (kind == TokenKind.URL || kind == TokenKind.EMAIL) {
            return TRAILING_PUNCTUATION.matcher(raw).replaceAll("").length();
        }
        return raw.strip().length();
    }

    private static String normalize(TokenKind kind, String raw) {
        return switch (kind) {
            case URL, EMAIL -> raw.toLowerCase(Locale.ROOT);
            case DIGITS -> NOT_DIGIT.matcher(raw).replaceAll("");
            case PHONE ->
                (raw.strip().startsWith("+") ? "+" : "")
                        + NOT_DIGIT.matcher(raw).replaceAll("");
            case MONEY -> raw.strip();
        };
    }

    private static boolean acceptable(TokenKind kind, String value) {
        return switch (kind) {
            case DIGITS -> value.length() >= MIN_DIGITS;
            case PHONE -> value.replace("+", "").length() >= MIN_PHONE_DIGITS;
            default -> true;
        };
    }

    private static boolean overlaps(boolean[] taken, int start, int end) {
        for (int i = start; i < end; i++) {
            if (taken[i]) {
                return true;
            }
        }
        return false;
    }

    private static void mark(boolean[] taken, int start, int end) {
        for (int i = start; i < end; i++) {
            taken[i] = true;
        }
    }
}
