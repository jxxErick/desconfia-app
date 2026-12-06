package br.dev.erick.scamradar.payment.detector;

import static br.dev.erick.scamradar.payment.model.BoletoBuilder.aBoleto;
import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Detection;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.SignalDetector;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.payment.dto.BoletoXray;
import br.dev.erick.scamradar.payment.model.PixCodeBuilder;
import br.dev.erick.scamradar.payment.model.Source;
import br.dev.erick.scamradar.payment.service.BankService;
import br.dev.erick.scamradar.payment.service.BoletoService;
import br.dev.erick.scamradar.payment.service.PixService;
import br.dev.erick.scamradar.shared.config.FileProperties;
import br.dev.erick.scamradar.shared.service.FileStorageService;
import br.dev.erick.scamradar.testing.SignalDetectorContract;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PaymentDetectorsTest {

    private static final Clock DECEMBER_FIRST =
            Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final Brands BRANDS = Brands.catalog();
    private static final BankService BANKS = new BankService(files());
    private static final BoletoService BOLETOS = new BoletoService(BANKS, DECEMBER_FIRST);
    private static final PixService PIX = new PixService();

    /** Itaú (341), R$ 150,00, due 04/12/2026. */
    private static final String ITAU_LINE = "34191.79001 01043.510047 79102.015009 1 16500000015000";

    /** The same boleto, as its bars carry it. */
    private static final String ITAU_BARS = aBoleto().barcode().digits();

    private static Detection detect(SignalDetector detector, String text) {
        return detector.detect(Evidence.of(text));
    }

    private static Evidence withBars(String text, String bars) {
        return Evidence.of(text, List.of(new DecodedCode(CodeFormat.ITF, bars)));
    }

    // the whole text came from a print, read by OCR
    private static Evidence readByOcr(String text) {
        return Evidence.of(text, List.of(), List.of(new Span(0, text.length())));
    }

    // the fifth digit of the bars is the general check digit: any other value does not add up
    private static String withWrongGeneralDigit(String bars) {
        int wrong = (bars.charAt(4) - '0' + 1) % 10;
        return bars.substring(0, 4) + wrong + bars.substring(5);
    }

    private static FileStorageService files() {
        try {
            return new FileStorageService(
                    new FileProperties(Files.createTempDirectory("banks").toString()));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Nested
    class CheckDigit extends SignalDetectorContract {

        private final BoletoCheckDigitDetector detector = new BoletoCheckDigitDetector(BOLETOS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void drawsTheXrayOfAValidBoletoWithoutAlarm() {
            var detection = detect(detector, "Segue o boleto: " + ITAU_LINE);

            assertThat(detection.signals()).isEmpty();
            assertThat(detection.findings()).extracting(Finding::kind).containsExactly("BOLETO");
        }

        @Test
        void flagsDigitsThatDoNotAddUp() {
            String text = "Segue o boleto: 34191.79011 01043.510047 79102.015009 1 16500000015000";

            var signal = detect(detector, text).signals().getFirst();

            assertThat(signal.severity()).isEqualTo(Severity.HIGH);
            assertThat(text.substring(signal.span().start(), signal.span().end()))
                    .startsWith("34191.79011");
        }

        @Test
        void barsThatRepeatTheLineConfirmItInsteadOfShowingTwice() {
            var detection = detector.detect(withBars("Segue o boleto: " + ITAU_LINE, ITAU_BARS));

            assertThat(detection.findings())
                    .singleElement()
                    .satisfies(finding ->
                            assertThat(((BoletoXray) finding).barsConfirmed()).isTrue());
        }

        @Test
        void barsAloneDrawTheirOwnXray() {
            var detection = detector.detect(withBars("", ITAU_BARS));

            assertThat(detection.findings()).singleElement().satisfies(finding -> {
                var xray = (BoletoXray) finding;
                assertThat(xray.source()).isEqualTo(Source.BARCODE);
                assertThat(xray.barsConfirmed()).isFalse();
                assertThat(xray.valid()).isTrue();
            });
        }

        @Test
        void aLinePrintedTwiceIsOneBoleto() {
            var detection =
                    detect(detector, "Recibo do pagador: " + ITAU_LINE + "\nFicha de compensação: " + ITAU_LINE);

            assertThat(detection.findings()).hasSize(1);
        }

        @Test
        void aLineReadByOcrWithAWrongDigitIsTakenForAMisread() {
            String misread = "34191.79011 01043.510047 79102.015009 1 16500000015000";

            assertThat(detector.supports(readByOcr("Boleto: " + misread))).isFalse();
            assertThat(detector.detect(readByOcr("Boleto: " + ITAU_LINE)).findings())
                    .extracting(Finding::kind)
                    .containsExactly("BOLETO");
        }

        @Test
        void misreadBarsAreDropped() {
            assertThat(detector.supports(withBars("", withWrongGeneralDigit(ITAU_BARS))))
                    .isFalse();
        }
    }

    @Nested
    class BarcodeMismatch extends SignalDetectorContract {

        private final BoletoBarcodeMismatchDetector detector = new BoletoBarcodeMismatchDetector(BANKS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void catchesALineEditedToPayAnotherAccount() {
            String text = "Linha digitável: "
                    + aBoleto().bank("237").amount("1500.00").build().digits();

            var signal = detector.detect(withBars(text, ITAU_BARS)).signals().getFirst();

            assertThat(signal.severity()).isEqualTo(Severity.CRITICAL);
            assertThat(signal.title()).isEqualTo("O número do boleto não bate com as barras");
            assertThat(signal.why()).contains("237", "341", "ITAÚ UNIBANCO", "1.500,00", "150,00");
            assertThat(text.substring(signal.span().start(), signal.span().end()))
                    .startsWith("237");
        }

        @Test
        void saysWhenOnlyTheAccountChanged() {
            String text =
                    aBoleto().freeField("9999999999999999999999999").build().digits();

            var signal = detector.detect(withBars(text, ITAU_BARS)).signals().getFirst();

            assertThat(signal.why())
                    .contains("os dados de quem recebe são outros")
                    .doesNotContain("o banco é");
        }

        @Test
        void staysQuietWhenTheBarsConfirmTheLine() {
            assertThat(detector.detect(withBars("Segue o boleto: " + ITAU_LINE, ITAU_BARS))
                            .signals())
                    .isEmpty();
        }

        @Test
        void neverBlamesABoletoForAMisreadBar() {
            String misread =
                    withWrongGeneralDigit(aBoleto().amount("1500.00").barcode().digits());

            assertThat(detector.supports(withBars(ITAU_LINE, misread))).isFalse();
        }

        @Test
        void leavesATypoInTheLineToTheCheckDigits() {
            String typo = "34191.79011 01043.510047 79102.015009 1 16500000015000";

            assertThat(detector.detect(withBars(
                                    typo, aBoleto().amount("1500.00").barcode().digits()))
                            .signals())
                    .isEmpty();
        }

        @Test
        void needsBothTheLineAndTheBars() {
            assertThat(detector.supports(Evidence.of(ITAU_LINE))).isFalse();
            assertThat(detector.supports(withBars("", ITAU_BARS))).isFalse();
        }
    }

    @Nested
    class BankMismatch extends SignalDetectorContract {

        private final BoletoBankMismatchDetector detector = new BoletoBankMismatchDetector(BRANDS, BANKS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void flagsABoletoFromAnotherBank() {
            var signal = detect(detector, "Banco do Brasil: sua fatura chegou. " + ITAU_LINE)
                    .signals()
                    .getFirst();

            assertThat(signal.why()).contains("Banco do Brasil").contains("341").contains("ITAÚ UNIBANCO");
        }

        @Test
        void acceptsTheBankOfTheBoleto() {
            assertThat(detect(detector, "Itaú: sua fatura chegou. " + ITAU_LINE).signals())
                    .isEmpty();
        }

        @Test
        void saysNothingWhenNoBankIsNamed() {
            assertThat(detect(detector, "Loja do bairro: " + ITAU_LINE).signals())
                    .isEmpty();
        }
    }

    @Nested
    class AmountMismatch extends SignalDetectorContract {

        private final BoletoAmountMismatchDetector detector = new BoletoAmountMismatchDetector(BOLETOS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void flagsADifferentAmount() {
            var signal = detect(detector, "Sua conta de R$ 89,90: " + ITAU_LINE)
                    .signals()
                    .getFirst();

            assertThat(signal.why()).contains("89,90").contains("150,00");
        }

        @Test
        void acceptsTheSameAmount() {
            assertThat(detect(detector, "Sua conta de R$ 150,00: " + ITAU_LINE).signals())
                    .isEmpty();
        }

        @Test
        void staysQuietWhenTheMessageQuotesNoAmount() {
            assertThat(detect(detector, "Pague pela linha digitável " + ITAU_LINE)
                            .signals())
                    .isEmpty();
        }
    }

    @Nested
    class Overdue extends SignalDetectorContract {

        private final BoletoOverdueDetector detector = new BoletoOverdueDetector(BOLETOS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void tellsWhenTheBoletoIsOverdue() {
            String line = aBoleto().dueDate(LocalDate.of(2026, 11, 10)).build().digits();

            var signal = detect(detector, "boleto " + line).signals().getFirst();

            assertThat(signal.severity()).isEqualTo(Severity.INFO);
            assertThat(signal.why()).contains("10/11/2026");
        }

        @Test
        void staysQuietBeforeTheDueDate() {
            assertThat(detect(detector, ITAU_LINE).signals()).isEmpty();
        }
    }

    @Nested
    class PixCode extends SignalDetectorContract {

        private final PixCodeDetector detector = new PixCodeDetector(PIX);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void drawsTheXrayOfAPixCodeInsideAMessage() {
            var detection = detect(detector, "Paga esse aqui: " + PixCodeBuilder.BCB_EXAMPLE + " valeu");

            assertThat(detection.signals()).isEmpty();
            assertThat(detection.findings()).extracting(Finding::kind).containsExactly("PIX");
        }

        @Test
        void flagsAnEditedCode() {
            String edited = PixCodeBuilder.BCB_EXAMPLE.replace("Fulano de Tal", "Fulano de Mal");

            assertThat(detect(detector, edited).signals())
                    .extracting(Signal::code)
                    .containsExactly("PIX_CRC_INVALID");
        }

        @Test
        void aCodeReadByOcrCountsOnlyWithAMatchingCrc() {
            String misread = PixCodeBuilder.BCB_EXAMPLE.replace("Fulano de Tal", "Fulano de TaI");

            assertThat(detector.supports(readByOcr("Copia e cola: " + misread))).isFalse();
            assertThat(detector.detect(readByOcr("Copia e cola: " + PixCodeBuilder.BCB_EXAMPLE))
                            .findings())
                    .extracting(Finding::kind)
                    .containsExactly("PIX");
        }
    }

    @Nested
    class ReceiverMismatch extends SignalDetectorContract {

        private final PixReceiverMismatchDetector detector = new PixReceiverMismatchDetector(BRANDS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void flagsAPixThatPaysSomeoneElse() {
            String code = aPixCode().receiver("JOAO DA SILVA", "RECIFE").build();

            var signal = detect(detector, "Shopee: pague seu pedido com este Pix " + code)
                    .signals()
                    .getFirst();

            assertThat(signal.title()).isEqualTo("Quem recebe não é Shopee");
            assertThat(signal.why()).contains("JOAO DA SILVA");
        }

        @Test
        void acceptsTheCompanyItself() {
            String code = aPixCode().receiver("SHOPEE LTDA", "SAO PAULO").build();

            assertThat(detect(detector, "Shopee: pague seu pedido " + code).signals())
                    .isEmpty();
        }

        @Test
        void ignoresABankNamedOnlyAsTheAppToPayWith() {
            String code = aPixCode().receiver("RENATO C ALVES", "CURITIBA").build();

            assertThat(detect(detector, "Tia, segue o Pix da rifa. É só colar no app do Itaú: " + code)
                            .signals())
                    .isEmpty();
        }

        @Test
        void stillFlagsABankThatSpeaksAndAsksForAPixToSomeoneElse() {
            String code = aPixCode().receiver("RENATO C ALVES", "CURITIBA").build();

            var signal = detect(detector, "Itaú: regularize sua fatura pelo Pix ou pague no app do Itaú: " + code)
                    .signals()
                    .getFirst();

            assertThat(signal.title()).isEqualTo("Quem recebe não é Itaú");
            assertThat(signal.confidence()).isEqualTo(0.7);
        }
    }

    @Nested
    class PersonalKey extends SignalDetectorContract {

        private final PixPersonalKeyDetector detector = new PixPersonalKeyDetector(BRANDS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void flagsACompanyChargingThroughAFreeEmailKey() {
            var signal = detect(detector, "Serasa: quite agora pelo Pix da chave serasa.acordo@gmail.com")
                    .signals()
                    .getFirst();

            assertThat(signal.why()).contains("Serasa").contains("e-mail");
        }

        @Test
        void flagsAShopThatDoesNotSayItsName() {
            var signal = detect(
                            detector,
                            "Segue o Pix da loja, a chave é o CPF do nosso gerente: 529.982.247-25. Pague em 30 minutos")
                    .signals()
                    .getFirst();

            assertThat(signal.why()).contains("uma loja ou empresa").contains("cpf");
            assertThat(signal.subject()).isNull();
        }

        @Test
        void aPersonPayingAPersonIsNoCompany() {
            assertThat(detect(detector, "Mãe, segue minha chave pix: 529.982.247-25")
                            .signals())
                    .isEmpty();
        }

        @Test
        void flagsAPhoneKeyWrittenWithoutCountryCode() {
            assertThat(detect(detector, "Shopee: pagamento somente no Pix para a chave 11987654321")
                            .signals())
                    .hasSize(1);
        }

        @Test
        void flagsACpfKeyInsideTheCode() {
            String code = aPixCode().key("52998224725").build();

            assertThat(detect(detector, "Correios: taxa de entrega " + code).signals())
                    .hasSize(1);
        }

        @Test
        void acceptsACompanyKey() {
            assertThat(detect(detector, "Serasa: pague pela chave 11222333000181")
                            .signals())
                    .isEmpty();
        }
    }

    @Nested
    class AmountMismatchPix extends SignalDetectorContract {

        private final PixAmountMismatchDetector detector = new PixAmountMismatchDetector();

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void flagsADifferentAmount() {
            String code = aPixCode().amount("189.90").build();

            assertThat(detect(detector, "Pedido de R$ 50,00: " + code).signals())
                    .hasSize(1);
        }

        @Test
        void acceptsTheSameAmount() {
            String code = aPixCode().amount("50.00").build();

            assertThat(detect(detector, "Pedido de R$ 50,00: " + code).signals())
                    .isEmpty();
        }

        @Test
        void staysQuietWhenTheMessageQuotesNoAmount() {
            String code = aPixCode().amount("189.90").build();

            assertThat(detect(detector, "Pix copia e cola: " + code).signals()).isEmpty();
        }
    }

    @Nested
    class UnknownPsp extends SignalDetectorContract {

        private final PixUnknownPspDetector detector = new PixUnknownPspDetector(BRANDS);

        @Override
        protected SignalDetector detector() {
            return detector;
        }

        @Test
        void flagsAnUnknownSite() {
            String code = aPixCode().dynamic("pix.golpe-pagamentos.xyz/qr/123").build();

            assertThat(detect(detector, code).signals())
                    .extracting(Signal::subject)
                    .containsExactly("pix.golpe-pagamentos.xyz");
        }

        @Test
        void acceptsBanksAndKnownGateways() {
            assertThat(detect(
                                    detector,
                                    aPixCode()
                                            .dynamic("qrpix.bradesco.com.br/qr/1")
                                            .build())
                            .signals())
                    .isEmpty();
            assertThat(detect(
                                    detector,
                                    aPixCode().dynamic("api.stone.com.br/pix/1").build())
                            .signals())
                    .isEmpty();
        }
    }

    @Test
    void decodedCodesFromImagesAreReadToo() {
        var evidence = Evidence.of(
                "",
                java.util.List.of(new br.dev.erick.scamradar.analysis.spi.DecodedCode(
                        br.dev.erick.scamradar.analysis.spi.CodeFormat.QR_CODE, PixCodeBuilder.BCB_EXAMPLE)));

        assertThat(new PixCodeDetector(PIX).detect(evidence).findings()).hasSize(1);
        assertThat(PaymentEvidence.pixCodes(evidence).getFirst().span()).isNull();
    }
}
