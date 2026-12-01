package br.dev.erick.scamradar.link;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.link.model.EditDistance;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.model.ParsedUrl;
import br.dev.erick.scamradar.link.parser.UrlParser;
import br.dev.erick.scamradar.link.service.LinkInspector;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LinkParsingTest {

    @Nested
    class Parser {

        @Test
        void findsTheRegistrableDomainUnderBrazilianSuffixes() {
            ParsedUrl url =
                    UrlParser.parse("https://Banco.Itau.com.br/login?x=1").orElseThrow();

            assertThat(url.scheme()).isEqualTo("https");
            assertThat(url.host()).isEqualTo("banco.itau.com.br");
            assertThat(url.registrableDomain()).isEqualTo("itau.com.br");
            assertThat(url.site()).isEqualTo("itau.com.br");
            assertThat(url.labels()).containsExactly("banco", "itau");
        }

        @Test
        void acceptsLinksWrittenWithoutScheme() {
            ParsedUrl url = UrlParser.parse("itau-seguranca-app.com/login").orElseThrow();

            assertThat(url.scheme()).isNull();
            assertThat(url.registrableDomain()).isEqualTo("itau-seguranca-app.com");
            assertThat(url.labels()).containsExactly("itau", "seguranca", "app");
        }

        @Test
        void treatsSharedHostingAsTheOwnersSite() {
            ParsedUrl url = UrlParser.parse("https://itau-cliente.vercel.app").orElseThrow();

            assertThat(url.registrableDomain()).isEqualTo("vercel.app");
            assertThat(url.site()).isEqualTo("itau-cliente.vercel.app");
        }

        @Test
        void recognizesRawIpAddresses() {
            ParsedUrl url = UrlParser.parse("http://189.10.20.30/pix").orElseThrow();

            assertThat(url.ipAddress()).isTrue();
            assertThat(url.registrableDomain()).isNull();
            assertThat(url.isPlainHttp()).isTrue();
        }

        @Test
        void keepsInternationalNamesAsPunycode() {
            ParsedUrl url = UrlParser.parse("https://itaú.com/entrar").orElseThrow();

            assertThat(url.host()).startsWith("xn--");
            assertThat(url.isPunycode()).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "http://", "não é link", "mailto:"})
        void ignoresWhatIsNotALink(String text) {
            assertThat(UrlParser.parse(text)).isEmpty();
        }
    }

    @Nested
    class Distance {

        @ParameterizedTest(name = "{0} x {1} = {2}")
        @CsvSource({
            "itau, itau, 0",
            "ltau, itau, 1",
            "itua, itau, 1",
            "nubamk, nubank, 1",
            "bradesco, bradsco, 1",
            "caixa, coisa, 2",
            "'', abc, 3"
        })
        void countsEditsWithSwapsAsOne(String a, String b, int expected) {
            assertThat(EditDistance.between(a, b)).isEqualTo(expected);
        }
    }

    @Nested
    class Inspector {

        private final LinkInspector inspector = new LinkInspector(Brands.catalog());

        private LinkFacts facts(String link) {
            return inspector.inspect(link).orElseThrow();
        }

        @ParameterizedTest
        @ValueSource(strings = {"https://www.itau.com.br/x", "bb.com.br", "app.nubank.com.br", "gov.br/valores"})
        void knowsOfficialSites(String link) {
            assertThat(facts(link).isOfficial()).isTrue();
            assertThat(facts(link).imitatedBrand()).isNull();
        }

        @ParameterizedTest(name = "{0} imita {1}")
        @CsvSource({
            "itau-seguranca-app.com, Itaú",
            "nubank.conta-segura.app, Nubank",
            "www.caixa-atualizacao.online, Caixa",
            "mercadolivre-cancelamento.site, Mercado Livre",
            "ltau.com, Itaú",
            "caixaseguranca.com, Caixa",
            "correios-rastreio.com, Correios"
        })
        void spotsImitations(String link, String brand) {
            LinkFacts facts = facts(link);

            assertThat(facts.isOfficial()).isFalse();
            assertThat(facts.imitatedBrand()).isEqualTo(brand);
        }

        @ParameterizedTest
        @ValueSource(strings = {"amazonia.org", "uberlandia.mg.gov.br", "receitas-da-vovo.com", "bbc.co.uk"})
        void doesNotSeeBrandsEverywhere(String link) {
            assertThat(facts(link).imitatedBrand()).isNull();
        }

        @Test
        void flagsTheCheapWarningSigns() {
            assertThat(facts("bit.ly/abc").shortener()).isTrue();
            assertThat(facts("promo.xyz").riskyTld()).isTrue();
            assertThat(facts("meu-banco.vercel.app").freeHosting()).isTrue();
            assertThat(facts("valoresareceber-gov.online").fakeGov()).isTrue();
            assertThat(facts("www.gov.br/receita").fakeGov()).isFalse();
            assertThat(facts("http://189.10.20.30/x").flags()).contains("Sem cadeado (http)");
        }
    }
}
