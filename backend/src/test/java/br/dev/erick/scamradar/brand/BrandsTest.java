package br.dev.erick.scamradar.brand;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class BrandsTest {

    private final Brands brands = Brands.catalog();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
            delimiter = '|',
            value = {
                "Itaú: seu acesso será bloqueado | Itaú",
                "CAIXA informa: seu cartão foi bloqueado | Caixa",
                "Saldo de FGTS liberado no seu nome | Caixa",
                "BB: compra suspeita no seu cartão | Banco do Brasil",
                "Correios: sua encomenda foi taxada | Correios",
                "Receita Federal: seu CPF será cancelado | Receita Federal",
                "Nubank: detectamos um acesso | Nubank",
                "promoção relâmpago Shopee | Shopee",
                "você tem valores a receber | Banco Central",
                "boleto da operadora Vivo em atraso | Vivo"
            })
    void findsTheBrandInTheMessage(String text, String brand) {
        assertThat(brands.mentionsIn(text))
                .extracting(mention -> mention.brand().name())
                .contains(brand);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Oi mãe, tudo bem?",
                "Claro, chego às 8h",
                "ganhei uma caixa de bombom",
                "fiquei vivo depois da maratona",
                "tim-tim! vamos brindar",
                "minha receita de bolo",
                "o interfone está quebrado"
            })
    void ignoresCommonWordsThatAreAlsoBrandNames(String text) {
        assertThat(brands.mentionsIn(text)).isEmpty();
    }

    @Test
    void pointsToTheNameInTheOriginalText() {
        String text = "Olá! O ITAÚ informa: atualize seus dados";

        BrandMention mention = brands.mentionsIn(text).getFirst();

        assertThat(text.substring(mention.start(), mention.end())).isEqualTo("ITAÚ");
    }

    @Test
    void listsEachBrandOnceInTextOrder() {
        List<BrandMention> mentions = brands.mentionsIn("Itaú, Bradesco e de novo Itaú");

        assertThat(mentions).extracting(mention -> mention.brand().name()).containsExactly("Itaú", "Bradesco");
    }

    @Test
    void knowsOfficialDomainsAndSubdomains() {
        BrandInfo itau = brands.byBankCode("341").orElseThrow();

        assertThat(itau.ownsHost("www.itau.com.br")).isTrue();
        assertThat(itau.ownsHost("itau.com.br")).isTrue();
        assertThat(itau.ownsHost("itau-seguranca-app.com")).isFalse();
        assertThat(itau.ownsHost("itau.com.br.golpe.xyz")).isFalse();
    }

    @Test
    void recognizesTheBrandInAReceiverName() {
        BrandInfo itau = brands.byBankCode("341").orElseThrow();

        assertThat(itau.isNamedIn("ITAU UNIBANCO SA")).isTrue();
        assertThat(itau.isNamedIn("JOAO DA SILVA")).isFalse();
    }

    @Test
    void mapsBankCodesToBrands() {
        assertThat(brands.byBankCode("104")).get().extracting(BrandInfo::name).isEqualTo("Caixa");
        assertThat(brands.byBankCode("999")).isEmpty();
    }
}
