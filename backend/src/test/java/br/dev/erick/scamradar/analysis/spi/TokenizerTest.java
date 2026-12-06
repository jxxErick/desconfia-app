package br.dev.erick.scamradar.analysis.spi;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class TokenizerTest {

    private static final String DYNAMIC_PIX = "00020101021226660014br.gov.bcb.pix2544pix.liberaencomenda.top/v2/cobv"
            + "/9f8e7d6c5b4a520400005303986540524.905802BR5921LIBERA ENCOMENDA LTDA6009SAO PAULO62070503***630431BD";

    private static final String STATIC_PIX_WITH_AN_EMAIL_KEY = "00020126420014br.gov.bcb.pix0120fulano.tal@gmail.com"
            + "5204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***6304ABCD";

    @Test
    void findsLinksWithAndWithoutScheme() {
        var evidence = Evidence.of("Acesse https://Itau.com.br/x ou itau-seguranca-app.com, ou www.caixa.online.");

        assertThat(evidence.tokens(TokenKind.URL))
                .extracting(Token::value)
                .containsExactly("https://itau.com.br/x", "itau-seguranca-app.com", "www.caixa.online");
    }

    @Test
    void keepsWhereEachTokenIs() {
        String text = "veja em bit.ly/abc agora";
        var token = Evidence.of(text).tokens(TokenKind.URL).getFirst();

        assertThat(text.substring(token.span().start(), token.span().end())).isEqualTo("bit.ly/abc");
    }

    @Test
    void findsBrazilianAndForeignPhones() {
        var evidence = Evidence.of("Liga (11) 98765-4321 ou +1 (415) 555-0199 ou 0800 591 2117");

        assertThat(evidence.tokens(TokenKind.PHONE)).extracting(Token::value).contains("11987654321", "+14155550199");
    }

    @Test
    void findsForeignPhonesWrittenWithSpaces() {
        var evidence = Evidence.of("ligue +44 20 7946 0958 ou +351 213 456 789");

        assertThat(evidence.tokens(TokenKind.PHONE))
                .extracting(Token::value)
                .containsExactly("+442079460958", "+351213456789");
        assertThat(evidence.tokens(TokenKind.DIGITS)).isEmpty();
    }

    @Test
    void readsOnlyTheLinkInsideADynamicPixCode() {
        String link = "pix.liberaencomenda.top/v2/cobv/9f8e7d6c5b4a";
        String text = "Pague com o Pix copia e cola " + DYNAMIC_PIX;

        assertThat(Evidence.of(text).tokens()).singleElement().satisfies(token -> {
            assertThat(token.kind()).isEqualTo(TokenKind.URL);
            assertThat(token.value()).isEqualTo(link);
            assertThat(text.substring(token.span().start(), token.span().end())).isEqualTo(link);
        });
    }

    @Test
    void readsNothingInsideAStaticPixCode() {
        assertThat(Evidence.of("Pix: " + STATIC_PIX_WITH_AN_EMAIL_KEY).tokens()).isEmpty();
    }

    @Test
    void findsEmailsBeforeTheirDomainLooksLikeALink() {
        var evidence = Evidence.of("chave serasa.acordo@gmail.com hoje");

        assertThat(evidence.tokens(TokenKind.EMAIL))
                .extracting(Token::value)
                .containsExactly("serasa.acordo@gmail.com");
        assertThat(evidence.tokens(TokenKind.URL)).isEmpty();
    }

    @Test
    void findsBoletoLinesAsDigits() {
        var evidence = Evidence.of("linha 34191.79001 01043.510047 79102.015009 1 16500000015000 ok");

        assertThat(evidence.tokens(TokenKind.DIGITS))
                .extracting(Token::value)
                .containsExactly("34191790010104351004779102015009116500000015000");
    }

    @Test
    void findsMoney() {
        var evidence = Evidence.of("pague R$ 1.234,56 ou R$39,90 ou 300 reais");

        assertThat(evidence.tokens(TokenKind.MONEY))
                .extracting(Token::value)
                .containsExactly("R$ 1.234,56", "R$39,90", "300 reais");
    }

    @Test
    void returnsTokensInTextOrder() {
        var tokens = Evidence.of("R$ 10 em bit.ly/a e (11) 98765-4321").tokens();

        assertThat(tokens).extracting(Token::kind).containsExactly(TokenKind.MONEY, TokenKind.URL, TokenKind.PHONE);
    }

    @ParameterizedTest
    @MethodSource("br.dev.erick.scamradar.testing.Corpus#allMessages")
    void tokensNeverOverlapAndStayInsideTheText(String text) {
        var tokens = Evidence.of(text).tokens();

        for (int i = 0; i < tokens.size(); i++) {
            assertThat(tokens.get(i).span().fitsIn(text)).isTrue();
            if (i > 0) {
                assertThat(tokens.get(i).span().start())
                        .isGreaterThanOrEqualTo(tokens.get(i - 1).span().end());
            }
        }
    }

    @Test
    void validatesValues() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new Span(5, 2))
                .isInstanceOf(IllegalArgumentException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> new Signal("X", Severity.LOW, 1.5, "t", "w", null, ScamType.GENERIC))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Detection.nothing().isEmpty()).isTrue();
        assertThat(Evidence.empty().isEmpty()).isTrue();
    }
}
