package br.dev.erick.scamradar.education.service;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.education.model.SeedCard;
import br.dev.erick.scamradar.shared.catalog.YamlCatalog;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import tools.jackson.core.type.TypeReference;

/** The catalog cards of the quiz (education/quiz-cards.yml). A broken card is a packaging bug: fail on startup. */
public final class SeedCards {

    static final int MAX_KEY = 60;
    static final int MAX_TEXT = 2000;
    static final int MAX_EXPLANATION = 1000;

    private static final List<SeedCard> CARDS = load();

    private SeedCards() {}

    public static List<SeedCard> all() {
        return CARDS;
    }

    private static List<SeedCard> load() {
        List<SeedCard> cards = YamlCatalog.read("/education/quiz-cards.yml", new TypeReference<List<SeedCard>>() {});
        Set<String> keys = new HashSet<>();
        for (SeedCard card : cards) {
            check(keys.add(card.key()), card, "repeated key");
            check(!card.key().isBlank() && card.key().length() <= MAX_KEY, card, "key size");
            check(card.scam() == (card.type() != null), card, "scam cards name their scam, the others do not");
            check(card.type() != ScamType.GENERIC, card, "GENERIC is not a scam to learn about");
            check(!card.text().isBlank() && card.text().length() <= MAX_TEXT, card, "text size");
            check(
                    !card.explanation().isBlank() && card.explanation().length() <= MAX_EXPLANATION,
                    card,
                    "explanation size");
        }
        return List.copyOf(cards);
    }

    private static void check(boolean ok, SeedCard card, String problem) {
        if (!ok) {
            throw new IllegalStateException("quiz card " + card.key() + ": " + problem);
        }
    }
}
