package br.dev.erick.scamradar.link.detector;

import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.link.dto.LinkXray;
import br.dev.erick.scamradar.link.model.OcrMisreads;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import br.dev.erick.scamradar.link.model.RdapStatus;
import br.dev.erick.scamradar.link.service.DomainAgeService;
import br.dev.erick.scamradar.link.service.LinkInspector;
import br.dev.erick.scamradar.link.service.UrlReputation;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LinkDetectorsTest {

    private static final LinkInspector INSPECTOR = new LinkInspector(Brands.catalog());
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneId.of("UTC"));

    private static List<Signal> signals(SignalDetector detector, String text) {
        return detector.detect(Evidence.of(text)).signals();
    }

    @Nested
    class Lookalike extends SignalDetectorContract {

        private final LookalikeDomainDetector detector = new LookalikeDomainDetector(INSPECTOR);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void namesTheImitatedBrand() {
            var signal = signals(detector, "Atualize seus dados em itau-seguranca-app.com hoje")
                    .getFirst();

            assertThat(signal.title()).isEqualTo("Parece site de Itaú, mas não é");
            assertThat(signal.subject()).isEqualTo("Itaú");
            assertThat(signal.why()).contains("itau.com.br");
        }

        @Test
        void trustsTheOfficialSite() {
            assertThat(signals(detector, "Acesse www.itau.com.br pelo app")).isEmpty();
        }
    }

    @Nested
    class Unofficial extends SignalDetectorContract {

        private final UnofficialLinkDetector detector = new UnofficialLinkDetector(INSPECTOR, Brands.catalog());

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void catchesABrandSendingToASiteWithoutItsName() {
            var signal = signals(detector, "Receita Federal: regularize seu CPF em cpf-regulariza.com hoje")
                    .getFirst();

            assertThat(signal.title()).isEqualTo("O link não é do site de Receita Federal");
            assertThat(signal.why()).contains("cpf-regulariza.com").contains("gov.br");
            assertThat(signal.severity()).isEqualTo(Severity.LOW);
        }

        @Test
        void leavesOfficialSitesImitationsAndShortenersToTheirOwnChecks() {
            assertThat(signals(detector, "Itaú: acesse www.itau.com.br")).isEmpty();
            assertThat(signals(detector, "Itaú: acesse itau-seguranca-app.com")).isEmpty();
            assertThat(signals(detector, "Itaú: veja bit.ly/abc")).isEmpty();
        }

        @Test
        void needsTheBrandOutsideTheAddress() {
            assertThat(signals(detector, "olha que notícia: g1.globo.com/economia/nubank-muda-app"))
                    .isEmpty();
            assertThat(signals(detector, "olha que notícia: g1.globo.com/economia"))
                    .isEmpty();
        }
    }

    @Nested
    class Flags {

        @Test
        void eachCheapSignHasItsOwnDetector() {
            assertThat(signals(new ShortenerDetector(INSPECTOR), "veja bit.ly/abc"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_SHORTENER");
            assertThat(signals(new RiskyTldDetector(INSPECTOR), "entre em promo-natal.xyz"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_RISKY_TLD");
            assertThat(signals(new RawIpDetector(INSPECTOR), "acesse http://189.10.20.30/pix"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_RAW_IP");
            assertThat(signals(new PlainHttpDetector(INSPECTOR), "acesse http://loja-qualquer.com.br"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_NO_TLS");
            assertThat(signals(new FreeHostingDetector(INSPECTOR), "meu-banco.vercel.app/login"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_FREE_HOSTING");
            assertThat(signals(new FakeGovDetector(INSPECTOR), "resgate em valoresareceber-gov.online"))
                    .extracting(Signal::severity)
                    .containsExactly(Severity.HIGH);
            assertThat(signals(new PunycodeDetector(INSPECTOR), "entre em https://itaú.com/x"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_PUNYCODE");
        }

        @Test
        void officialSitesAreNotFlagged() {
            assertThat(signals(new PlainHttpDetector(INSPECTOR), "http://www.bb.com.br"))
                    .isEmpty();
            assertThat(signals(new FakeGovDetector(INSPECTOR), "www.gov.br/receitafederal"))
                    .isEmpty();
        }
    }

    @Nested
    class Contracts {

        @Nested
        class Shortener extends SignalDetectorContract {
            @Override
            protected SignalDetector detector() {
                return new ShortenerDetector(INSPECTOR);
            }
        }

        @Nested
        class FakeGov extends SignalDetectorContract {
            @Override
            protected SignalDetector detector() {
                return new FakeGovDetector(INSPECTOR);
            }
        }
    }

    @Nested
    class DomainAge extends SignalDetectorContract {

        private final DomainAgeService ages = mock(DomainAgeService.class);
        private final DomainAgeDetector detector = new DomainAgeDetector(INSPECTOR, ages, NOW);

        @Override
        protected SignalDetector detector() {
            when(ages.lookup(anyString())).thenReturn(Optional.empty());
            return detector;
        }

        @Test
        void flagsASiteCreatedDaysAgoAndDrawsTheXray() {
            when(ages.lookup("caixa-atualizacao.online"))
                    .thenReturn(
                            Optional.of(new RdapAnswer(RdapStatus.FOUND, Instant.parse("2026-11-28T15:00:00Z"), "x")));

            var detection = detector.detect(Evidence.of("Regularize em www.caixa-atualizacao.online"));

            assertThat(detection.signals().getFirst().title()).isEqualTo("Site criado há 3 dias");
            assertThat(detection.signals().getFirst().severity()).isEqualTo(Severity.HIGH);
            LinkXray xray = (LinkXray) detection.findings().getFirst();
            assertThat(xray.ageDays()).isEqualTo(3);
            assertThat(xray.imitatedBrand()).isEqualTo("Caixa");
        }

        @Test
        void aFewMonthsOldIsOnlyAWeakSign() {
            when(ages.lookup("loja-nova.com.br"))
                    .thenReturn(
                            Optional.of(new RdapAnswer(RdapStatus.FOUND, Instant.parse("2026-08-01T00:00:00Z"), "x")));

            assertThat(signals(detector, "compre em loja-nova.com.br"))
                    .extracting(Signal::severity)
                    .containsExactly(Severity.LOW);
        }

        @Test
        void neverAsksAboutOfficialSites() {
            var detection = detector.detect(Evidence.of("entre em www.itau.com.br"));

            assertThat(detection.signals()).isEmpty();
            assertThat(detection.findings()).extracting(Finding::kind).containsExactly("LINK");
            assertThat(((LinkXray) detection.findings().getFirst()).ageStatus()).isEqualTo("OFF");
        }
    }

    @Nested
    class FromQrCodes {

        @Test
        void aLinkInAQrCodeIsCheckedLikeAWrittenOne() {
            var detector = new LookalikeDomainDetector(INSPECTOR);
            var evidence = scanned("", "https://itau-seguranca-app.com/login");

            assertThat(detector.supports(evidence)).isTrue();
            var signal = detector.detect(evidence).signals().getFirst();
            assertThat(signal.title()).isEqualTo("Parece site de Itaú, mas não é");
            assertThat(signal.span()).isNull();
            assertThat(signal.why()).endsWith("Esse link estava no QR code.");
        }

        @Test
        void aPixCodeIsNoLinkEvenWithTheBankAddressInside() {
            String dynamic = aPixCode().dynamic("pix.example.com/qr/v2/abc").build();

            assertThat(LinkEvidence.hasLinks(scanned("", dynamic))).isFalse();
        }

        @Test
        void theBrandInTheTextAndTheLinkInTheQrCode() {
            var detector = new UnofficialLinkDetector(INSPECTOR, Brands.catalog());

            var detection = detector.detect(
                    scanned("Receita Federal: aponte a câmera para regularizar seu CPF", "https://cpf-regulariza.com"));

            assertThat(detection.signals()).extracting(Signal::code).containsExactly("LINK_NOT_OFFICIAL");
        }

        @Test
        void theXrayTellsTheAddressCameFromAQrCode() {
            var detection = ageDetector().detect(scanned("", "https://loja-nova.com.br/pix"));

            assertThat(detection.findings())
                    .singleElement()
                    .satisfies(finding ->
                            assertThat(((LinkXray) finding).fromQrCode()).isTrue());
        }

        @Test
        void aLinkBothWrittenAndInTheQrCodeIsShownOnce() {
            var detection = ageDetector()
                    .detect(scanned("Pague em https://loja-nova.com.br/pix", "https://loja-nova.com.br/pix"));

            assertThat(detection.findings())
                    .singleElement()
                    .satisfies(finding ->
                            assertThat(((LinkXray) finding).fromQrCode()).isFalse());
        }

        private static DomainAgeDetector ageDetector() {
            DomainAgeService ages = mock(DomainAgeService.class);
            when(ages.lookup(anyString())).thenReturn(Optional.empty());
            return new DomainAgeDetector(INSPECTOR, ages, NOW);
        }

        private static Evidence scanned(String text, String payload) {
            return Evidence.of(text, List.of(new DecodedCode(CodeFormat.QR_CODE, payload)));
        }
    }

    @Nested
    class ReadByOcr {

        private final LookalikeDomainDetector lookalike = new LookalikeDomainDetector(INSPECTOR);

        @Test
        void anOfficialAddressWithAMisreadLetterIsNoImitation() {
            assertThat(lookalike
                            .detect(fromAPrint("Acesse ltau.com.br pelo app"))
                            .signals())
                    .isEmpty();
            assertThat(lookalike.detect(fromAPrint("Acesse nubank.corn.br")).signals())
                    .isEmpty();
            assertThat(signals(lookalike, "Acesse ltau.com.br pelo app"))
                    .extracting(Signal::code)
                    .containsExactly("LINK_LOOKALIKE");
        }

        @Test
        void anImitationIsStillAnImitationInAPrint() {
            assertThat(lookalike
                            .detect(fromAPrint("Atualize em itau-seguranca-app.com"))
                            .signals())
                    .extracting(Signal::code)
                    .containsExactly("LINK_LOOKALIKE");
        }

        @Test
        void misreadsShareOneShape() {
            assertThat(OcrMisreads.canonical("ltau.corn.br")).isEqualTo(OcrMisreads.canonical("itau.com.br"));
            assertThat(OcrMisreads.canonical("itaú.c0m.br")).isEqualTo(OcrMisreads.canonical("itau.com.br"));
            assertThat(OcrMisreads.canonical("itau-seguranca.com")).isNotEqualTo(OcrMisreads.canonical("itau.com.br"));
        }

        private static Evidence fromAPrint(String text) {
            return Evidence.of(text, List.of(), List.of(new Span(0, text.length())));
        }
    }

    @Nested
    class Flagged {

        @Test
        void reportsLinksOnTheBlocklist() {
            UrlReputation reputation = new UrlReputation() {
                @Override
                public boolean isOn() {
                    return true;
                }

                @Override
                public List<String> flagged(List<String> urls) {
                    return urls.stream().filter(url -> url.contains("golpe")).toList();
                }
            };
            var detector = new FlaggedLinkDetector(INSPECTOR, reputation);

            assertThat(signals(detector, "veja golpe-premio.com e itau.com.br"))
                    .extracting(Signal::subject)
                    .containsExactly("golpe-premio.com");
        }

        @Test
        void staysOffWithoutAKey() {
            UrlReputation off = new UrlReputation() {
                @Override
                public boolean isOn() {
                    return false;
                }

                @Override
                public List<String> flagged(List<String> urls) {
                    return List.of();
                }
            };

            assertThat(new FlaggedLinkDetector(INSPECTOR, off).supports(Evidence.of("golpe.com")))
                    .isFalse();
        }
    }
}
