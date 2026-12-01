package br.dev.erick.scamradar.payment.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PixKeyTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "529.982.247-25, CPF",
        "11.222.333/0001-81, CNPJ",
        "12.ABC.345/01DE-35, CNPJ",
        "+5511987654321, PHONE",
        "Loja@Exemplo.com.br, EMAIL",
        "123E4567-E12B-12D1-A456-426655440000, RANDOM"
    })
    void recognizesEveryKind(String raw, String type) {
        assertThat(PixKey.parse(raw)).get().extracting(PixKey::type).isEqualTo(type);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "11987654321x", "+15551234567", "529.982.247-24", "nao-e-chave"})
    void refusesWhatIsNotAKey(String raw) {
        assertThat(PixKey.parse(raw)).isEmpty();
    }

    @Test
    void normalizesKeys() {
        assertThat(PixKey.parse("Loja@Exemplo.com.br"))
                .get()
                .extracting(PixKey::value)
                .isEqualTo("loja@exemplo.com.br");
        assertThat(PixKey.parse("529.982.247-25"))
                .get()
                .extracting(PixKey::value)
                .isEqualTo("52998224725");
    }

    @Test
    void labelsEveryKindInPortuguese() {
        assertThat(PixKey.label(new PixKey.Cpf("52998224725"))).isEqualTo("CPF (pessoa física)");
        assertThat(PixKey.label(new PixKey.Cnpj("11222333000181"))).isEqualTo("CNPJ (empresa)");
        assertThat(PixKey.label(new PixKey.Phone("+5511987654321"))).isEqualTo("Telefone");
        assertThat(PixKey.label(new PixKey.Email("a@b.com"))).isEqualTo("E-mail");
        assertThat(PixKey.label(new PixKey.RandomKey("x"))).isEqualTo("Chave aleatória");
    }

    @Test
    void tellsPersonalKeysApart() {
        assertThat(PixKey.isPersonal(new PixKey.Cpf("52998224725"))).isTrue();
        assertThat(PixKey.isPersonal(new PixKey.Phone("+5511987654321"))).isTrue();
        assertThat(PixKey.isPersonal(new PixKey.Email("fulano123@gmail.com"))).isTrue();
        assertThat(PixKey.isPersonal(new PixKey.Email("financeiro@loja.com.br")))
                .isFalse();
        assertThat(PixKey.isPersonal(new PixKey.Cnpj("11222333000181"))).isFalse();
        assertThat(PixKey.isPersonal(new PixKey.RandomKey("123e4567-e12b-12d1-a456-426655440000")))
                .isFalse();
    }
}
