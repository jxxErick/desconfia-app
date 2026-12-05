package br.dev.erick.scamradar.ai.service;

import br.dev.erick.scamradar.ai.model.WrittenExplanation;
import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.TokenKind;
import br.dev.erick.scamradar.analysis.spi.Tokenizer;
import br.dev.erick.scamradar.shared.text.TextNormalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks the AI's explanation before anyone reads it (docs/02-design.md §9): a sane size, steps to follow, no
 * reassurance ("pode pagar", "não é golpe") and no phone, link, e-mail or long number, which the AI could only invent or
 * copy from the scammer. Anything off and the template stays.
 */
public final class ExplanationCheck {

    static final int MIN_SUMMARY = 20;
    static final int MAX_SUMMARY = 600;
    static final int MAX_STEPS = 5;
    static final int MAX_STEP = 200;

    private static final Logger log = LoggerFactory.getLogger(ExplanationCheck.class);

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern EMPHASIS = Pattern.compile("\\*\\*|__");
    private static final Pattern LIST_MARKER = Pattern.compile("^(?:[-*•]|\\d{1,2}[.)])\\s+");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\d(?:[\\s.-]?\\d){7,}");

    // over folded text (lowercase, no accents): what would tell the reader to relax under a warning
    private static final List<Pattern> REASSURANCE = Stream.of(
                    "(?<!nao )\\bpode (pagar|clicar|transferir|fazer o pix|responder|ficar tranquil|ficar sossegad)",
                    "\\b(fique|fica) (tranquil|sossegad|despreocupad)",
                    "\\b(nao|nem) (e|parece|parece ser|ha|tem|existe) (um |nenhum |sinal de )?golpe\\b",
                    "\\b(mensagem|site|link|boleto|pedido|cobranca|numero|pagina|contato|isso|ela|ele|conta|chave"
                            + "|empresa|loja) (e|esta) (totalmente |completamente |realmente |mesmo )?"
                            + "(segur[oa]|legitim[oa]|confiavel|verdadeir[oa]|oficial|real)\\b",
                    "(?<!nao )\\be (totalmente |completamente )?segur[oa] (pagar|clicar|transferir|responder|fazer"
                            + "|abrir|acessar)",
                    "\\besta tudo (certo|bem|ok)\\b")
            .map(Pattern::compile)
            .toList();

    private ExplanationCheck() {}

    public static Optional<Explanation> check(WrittenExplanation answer) {
        String summary = clean(answer.summary());
        if (summary.length() < MIN_SUMMARY || summary.length() > MAX_SUMMARY) {
            return rejected("summary size");
        }
        List<String> steps = new ArrayList<>();
        for (String step : answer.stepsOrNone()) {
            String cleaned = LIST_MARKER.matcher(clean(step)).replaceFirst("");
            if (cleaned.length() > MAX_STEP) {
                return rejected("step size");
            }
            if (!cleaned.isEmpty() && steps.size() < MAX_STEPS) {
                steps.add(cleaned);
            }
        }
        if (steps.isEmpty()) {
            return rejected("no steps");
        }
        List<String> all = Stream.concat(Stream.of(summary), steps.stream()).toList();
        if (all.stream().anyMatch(ExplanationCheck::reassures)) {
            return rejected("reassurance");
        }
        if (all.stream().anyMatch(ExplanationCheck::hasContact)) {
            return rejected("contact");
        }
        return Optional.of(new Explanation(summary, steps, true));
    }

    private static String clean(@Nullable String text) {
        if (text == null) {
            return "";
        }
        return SPACES.matcher(EMPHASIS.matcher(text).replaceAll(""))
                .replaceAll(" ")
                .strip();
    }

    private static boolean reassures(String text) {
        String folded = TextNormalizer.normalize(text);
        return REASSURANCE.stream().anyMatch(pattern -> pattern.matcher(folded).find());
    }

    private static boolean hasContact(String text) {
        return LONG_NUMBER.matcher(text).find()
                || Tokenizer.tokenize(text).stream()
                        .anyMatch(token -> token.kind() == TokenKind.URL || token.kind() == TokenKind.EMAIL);
    }

    private static Optional<Explanation> rejected(String reason) {
        log.warn("AI explanation rejected: {}", reason);
        return Optional.empty();
    }
}
