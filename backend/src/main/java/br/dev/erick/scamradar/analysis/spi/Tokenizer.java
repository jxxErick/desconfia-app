package br.dev.erick.scamradar.analysis.spi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds links, phones, e-mails, long digit runs and money amounts in a text, keeping where each one is. Plain regex
 * on purpose: fast, deterministic and enough for detectors to start from. A Pix code is left whole for the payment
 * detectors: of what is inside it, only the link of a dynamic code becomes a token.
 */
public final class Tokenizer {

    /** A Pix copy-and-paste code (BR Code), from its header to its CRC. */
    public static final Pattern PIX_CODE = Pattern.compile("000201.*?6304[0-9A-Fa-f]{4}");

    private static final String PIX_GUI = "br.gov.bcb.pix";
    private static final int FIRST_ACCOUNT_ID = 26;
    private static final int LAST_ACCOUNT_ID = 51;
    private static final String PIX_ACCOUNT_GUI_ID = "00";
    private static final String PIX_URL_ID = "25";

    private static final Pattern EMAIL =
            Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern URL = Pattern.compile(
            "(?:https?://|www\\.)[^\\s<>\"']+"
                    + "|\\b(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:com|net|org|br|info|xyz|top|online|site|app"
                    + "|io|ly|me|co|shop|store|live|club|vip|cc|tk|ml|ga|cf|gq|ru|cn|biz|us|link|click|page|dev"
                    + "|icu|buzz|win|bet|pro|tv|gl|gd|is|to|in|cloud|digital|email|life|world)"
                    + "(?::\\d{2,5})?(?:/[^\\s<>\"']*)?",
            Pattern.CASE_INSENSITIVE);

    // read before the digit runs: "+44 20 7946 0958" would otherwise be taken for a long number
    private static final Pattern INTERNATIONAL_PHONE =
            Pattern.compile("\\+\\d{1,3}[\\s.-]?\\(?\\d{1,4}\\)?(?:[\\s.-]?\\d{2,5}){2,4}");

    private static final Pattern LOCAL_PHONE = Pattern.compile("\\(?\\b\\d{2}\\)?[\\s.-]?9?\\d{4}[\\s.-]?\\d{4}\\b");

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
        collectPixCodes(text, taken, tokens);
        collect(EMAIL, TokenKind.EMAIL, text, taken, tokens);
        collect(URL, TokenKind.URL, text, taken, tokens);
        collect(MONEY, TokenKind.MONEY, text, taken, tokens);
        collect(INTERNATIONAL_PHONE, TokenKind.PHONE, text, taken, tokens);
        collect(DIGITS, TokenKind.DIGITS, text, taken, tokens);
        collect(LOCAL_PHONE, TokenKind.PHONE, text, taken, tokens);
        tokens.sort(Comparator.comparingInt(token -> token.span().start()));
        return List.copyOf(tokens);
    }

    /**
     * Marks each Pix code as taken, so no part of it is read as a link, an e-mail or a number; the link of a dynamic
     * code (item 25 of the Pix account) becomes a link token, so the link checks see that address and nothing else.
     */
    private static void collectPixCodes(String text, boolean[] taken, List<Token> tokens) {
        Matcher matcher = PIX_CODE.matcher(text);
        while (matcher.find()) {
            pixLink(text, matcher.start(), matcher.end()).ifPresent(tokens::add);
            mark(taken, matcher.start(), matcher.end());
        }
    }

    /** The link of a dynamic Pix code: item 25 of the account item (26 to 51) whose item 00 is the Pix GUI. */
    private static Optional<Token> pixLink(String text, int start, int end) {
        for (Item item : items(text, start, end)) {
            int id = Integer.parseInt(item.id());
            if (id < FIRST_ACCOUNT_ID || id > LAST_ACCOUNT_ID) {
                continue;
            }
            List<Item> account = items(text, item.start(), item.end());
            boolean pix = account.stream()
                    .anyMatch(sub -> sub.id().equals(PIX_ACCOUNT_GUI_ID)
                            && sub.value(text).equalsIgnoreCase(PIX_GUI));
            if (pix) {
                return account.stream()
                        .filter(sub -> sub.id().equals(PIX_URL_ID) && sub.end() > sub.start())
                        .findFirst()
                        .map(sub -> new Token(
                                TokenKind.URL,
                                sub.value(text).toLowerCase(Locale.ROOT),
                                new Span(sub.start(), sub.end())));
            }
        }
        return Optional.empty();
    }

    /** The id-length-value items between start and end; none when an id or a length is off. */
    private static List<Item> items(String text, int start, int end) {
        var items = new ArrayList<Item>();
        int at = start;
        while (at < end) {
            if (at + 4 > end || !twoDigits(text, at) || !twoDigits(text, at + 2)) {
                return List.of();
            }
            int valueStart = at + 4;
            int valueEnd = valueStart + Integer.parseInt(text.substring(at + 2, at + 4));
            if (valueEnd > end) {
                return List.of();
            }
            items.add(new Item(text.substring(at, at + 2), valueStart, valueEnd));
            at = valueEnd;
        }
        return items;
    }

    private static boolean twoDigits(String text, int at) {
        return isAsciiDigit(text.charAt(at)) && isAsciiDigit(text.charAt(at + 1));
    }

    private static boolean isAsciiDigit(char c) {
        return c >= '0' && c <= '9';
    }

    /** One item of a Pix code, with where its value is in the text. */
    private record Item(String id, int start, int end) {

        String value(String text) {
            return text.substring(start, end);
        }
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
