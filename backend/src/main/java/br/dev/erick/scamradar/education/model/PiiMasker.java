package br.dev.erick.scamradar.education.model;

import br.dev.erick.scamradar.analysis.spi.Token;
import br.dev.erick.scamradar.analysis.spi.Tokenizer;
import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import br.dev.erick.scamradar.shared.text.TextNormalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.core.type.TypeReference;

/**
 * Takes the personal data out of a real case before it becomes a quiz card (RF39): phones, CPF/CNPJ, e-mails, Pix
 * codes and keys, amounts and names. Links keep only the site, which is the lesson. A first pass: a guardian reads and
 * approves every card, and approval is refused while {@link #leftovers} finds anything.
 */
public final class PiiMasker {

    static final String PHONE = "[telefone]";
    static final String CPF = "[CPF]";
    static final String CNPJ = "[CNPJ]";
    static final String EMAIL = "[e-mail]";
    static final String PIX_CODE = "[código Pix]";
    static final String PIX_KEY = "[chave Pix]";
    static final String BOLETO = "[código do boleto]";
    static final String NUMBER = "[número]";
    static final String AMOUNT = "[valor]";
    static final String NAME = "[nome]";

    /** A Pix "copia e cola": from the format indicator to the CRC; the merchant name inside may have spaces. */
    private static final Pattern BR_CODE = Pattern.compile("000201.*?6304[0-9A-Fa-f]{4}", Pattern.DOTALL);

    private static final Pattern RANDOM_KEY = Pattern.compile(
            "\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b", Pattern.CASE_INSENSITIVE);

    /** Amounts the tokenizer leaves half done: "1.500 reais", "10 mil". */
    private static final Pattern AMOUNT_WORDS = Pattern.compile(
            "\\b\\d{1,3}(?:\\.\\d{3})+(?:,\\d{2})?\\s?reais\\b|\\b\\d+(?:,\\d+)?\\s?mil(?:\\s?reais)?\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern CPF_FORMAT = Pattern.compile("\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}");
    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    private static final Pattern SCHEME = Pattern.compile("^(?i)https?://");

    /** A name right after these is a shop or a place: "Magazine Luiza", "São Paulo", "Santa Rita". */
    private static final Set<String> NOT_A_PERSON_AFTER = Set.of("magazine", "lojas", "loja", "sao", "santa", "santo");

    /** "Maria da Silva" is one name. */
    private static final Set<String> NAME_LINKS = Set.of("da", "de", "do", "das", "dos");

    private static final Names NAMES = YamlCatalog.read("/education/person-names.yml", new TypeReference<Names>() {});

    private PiiMasker() {}

    public static String mask(String text) {
        var replacements = new ArrayList<Replacement>();
        var taken = new boolean[text.length()];
        collect(BR_CODE, PIX_CODE, text, taken, replacements);
        collect(RANDOM_KEY, PIX_KEY, text, taken, replacements);
        collect(AMOUNT_WORDS, AMOUNT, text, taken, replacements);
        for (Token token : Tokenizer.tokenize(text)) {
            int start = token.span().start();
            int end = token.span().end();
            String raw = text.substring(start, end);
            String replacement = switch (token.kind()) {
                case EMAIL -> EMAIL;
                case URL -> siteOf(raw);
                case MONEY -> AMOUNT;
                case PHONE -> PHONE;
                case DIGITS -> digitsPlaceholder(raw, token.value());
            };
            // "+55 11 ..." loses the plus too
            if (PHONE.equals(replacement) && start > 0 && text.charAt(start - 1) == '+') {
                start--;
            }
            add(new Replacement(start, end, replacement), taken, replacements);
        }
        names(text, taken, replacements);

        var masked = new StringBuilder(text);
        replacements.stream()
                .sorted(Comparator.comparingInt(Replacement::start).reversed())
                .forEach(replacement -> masked.replace(replacement.start(), replacement.end(), replacement.text()));
        return masked.toString();
    }

    /** What still looks personal, in the order of {@link Leftover}; names are left to the guardian's eyes. */
    public static Set<Leftover> leftovers(String text) {
        Set<Leftover> found = EnumSet.noneOf(Leftover.class);
        if (BR_CODE.matcher(text).find()) {
            found.add(Leftover.PIX_CODE);
        }
        if (RANDOM_KEY.matcher(text).find()) {
            found.add(Leftover.PIX_KEY);
        }
        for (Token token : Tokenizer.tokenize(text)) {
            switch (token.kind()) {
                case EMAIL -> found.add(Leftover.EMAIL);
                case PHONE -> found.add(Leftover.PHONE);
                case DIGITS ->
                    found.add(leftoverOf(
                            text.substring(token.span().start(), token.span().end()), token.value()));
                default -> {
                    // links and amounts may stay
                }
            }
        }
        return found;
    }

    private static String digitsPlaceholder(String raw, String digits) {
        return switch (leftoverOf(raw, digits)) {
            case PHONE -> PHONE;
            case DOCUMENT -> digits.length() == 14 ? CNPJ : CPF;
            default -> digits.length() >= 44 ? BOLETO : NUMBER;
        };
    }

    /** A CPF written as one ("529.982.247-25") is a CPF even when its third digit makes it look like a phone. */
    private static Leftover leftoverOf(String raw, String digits) {
        if (!CPF_FORMAT.matcher(raw).matches() && looksLikePhone(digits)) {
            return Leftover.PHONE;
        }
        return digits.length() == 11 || digits.length() == 14 ? Leftover.DOCUMENT : Leftover.NUMBER;
    }

    /** "11987654321" (area code + mobile) or with the country code, "5511987654321". */
    private static boolean looksLikePhone(String digits) {
        String local = (digits.length() == 12 || digits.length() == 13) && digits.startsWith("55")
                ? digits.substring(2)
                : digits;
        return local.length() == 11 && local.charAt(0) != '0' && local.charAt(2) == '9';
    }

    /** "https://itau-desbloqueio.top/login?id=42" becomes "itau-desbloqueio.top/…": the site is the lesson. */
    private static String siteOf(String url) {
        String rest = SCHEME.matcher(url).replaceFirst("");
        int cut = indexOfAny(rest, "/?#");
        String host = cut < 0 ? rest : rest.substring(0, cut);
        host = host.substring(host.lastIndexOf('@') + 1);
        boolean more = cut >= 0 && rest.length() > cut + 1;
        return more ? host + "/…" : host;
    }

    private static int indexOfAny(String text, String characters) {
        for (int i = 0; i < text.length(); i++) {
            if (characters.indexOf(text.charAt(i)) >= 0) {
                return i;
            }
        }
        return -1;
    }

    /** Runs of names become one "[nome]": "Maria da Silva Santos". */
    private static void names(String text, boolean[] taken, List<Replacement> replacements) {
        List<Word> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(text);
        while (matcher.find()) {
            words.add(new Word(
                    matcher.start(), matcher.end(), matcher.group(), TextNormalizer.normalize(matcher.group())));
        }
        int i = 0;
        while (i < words.size()) {
            if (!isName(words, i)) {
                i++;
                continue;
            }
            int last = endOfRun(text, words, i);
            if (last == i && !NAMES.always().contains(words.get(i).folded()) && opensSentence(text, words.get(i))) {
                // the capital says nothing here: "Graças a Deus", "Luz cortada desde ontem"
                i++;
                continue;
            }
            add(new Replacement(words.get(i).start(), words.get(last).end(), NAME), taken, replacements);
            i = last + 1;
        }
    }

    private static int endOfRun(String text, List<Word> words, int first) {
        int last = first;
        while (true) {
            if (last + 1 < words.size()
                    && isName(words, last + 1)
                    && blankBetween(text, words.get(last), words.get(last + 1))) {
                last++;
            } else if (last + 2 < words.size()
                    && NAME_LINKS.contains(words.get(last + 1).folded())
                    && isName(words, last + 2)
                    && blankBetween(text, words.get(last), words.get(last + 1))
                    && blankBetween(text, words.get(last + 1), words.get(last + 2))) {
                last += 2;
            } else {
                return last;
            }
        }
    }

    /** At the start of the text, of a line or after ".", "!", "?" or "…", past quotes and brackets. */
    private static boolean opensSentence(String text, Word word) {
        int i = word.start() - 1;
        while (i >= 0 && " \t\"'“‘(«*-–—".indexOf(text.charAt(i)) >= 0) {
            i--;
        }
        return i < 0 || ".!?…\n\r".indexOf(text.charAt(i)) >= 0;
    }

    private static boolean isName(List<Word> words, int index) {
        Word word = words.get(index);
        if (index > 0 && NOT_A_PERSON_AFTER.contains(words.get(index - 1).folded())) {
            return false;
        }
        if (NAMES.always().contains(word.folded())) {
            return true;
        }
        return Character.isUpperCase(word.original().charAt(0))
                && NAMES.capitalizedOnly().contains(word.folded());
    }

    private static boolean blankBetween(String text, Word before, Word after) {
        return text.substring(before.end(), after.start()).isBlank();
    }

    private static void collect(
            Pattern pattern, String placeholder, String text, boolean[] taken, List<Replacement> replacements) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            add(new Replacement(matcher.start(), matcher.end(), placeholder), taken, replacements);
        }
    }

    /** The first one to claim a stretch of text keeps it: Pix codes and links win over the names inside them. */
    private static void add(Replacement replacement, boolean[] taken, List<Replacement> replacements) {
        for (int i = replacement.start(); i < replacement.end(); i++) {
            if (taken[i]) {
                return;
            }
        }
        for (int i = replacement.start(); i < replacement.end(); i++) {
            taken[i] = true;
        }
        replacements.add(replacement);
    }

    private record Replacement(int start, int end, String text) {}

    private record Word(int start, int end, String original, String folded) {}

    private record Names(Set<String> always, Set<String> capitalizedOnly) {}
}
