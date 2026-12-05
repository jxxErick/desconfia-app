package br.dev.erick.scamradar.education;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.education.model.SeedCard;
import br.dev.erick.scamradar.education.service.SeedCards;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class SeedCardsTest {

    @Test
    void theCatalogMixesScamsAndHarmlessMessages() {
        List<SeedCard> cards = SeedCards.all();

        assertThat(cards.stream().filter(SeedCard::scam).count()).isGreaterThanOrEqualTo(12);
        assertThat(cards.stream().filter(card -> !card.scam()).count()).isGreaterThanOrEqualTo(10);
    }

    @Test
    void everyScamOfTheLibraryHasACard() {
        List<ScamType> withCards = SeedCards.all().stream()
                .map(SeedCard::type)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        assertThat(withCards)
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(ScamType.values())
                        .filter(type -> type != ScamType.GENERIC)
                        .toList());
    }

    @Test
    void theExplanationDoesNotRepeatTheAnswer() {
        assertThat(SeedCards.all())
                .allSatisfy(card -> assertThat(card.explanation())
                        .doesNotStartWith("É golpe")
                        .doesNotStartWith("Não é golpe"));
    }
}
