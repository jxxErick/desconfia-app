package br.dev.erick.scamradar.analysis.spi;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class TokenizerTest {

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
