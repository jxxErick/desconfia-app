package br.dev.erick.scamradar.payment.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.payment.parser.TlvReader;
import br.dev.erick.scamradar.payment.parser.TlvReader.Tlv;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** CRC16, EMV items and tax ids. */
class PixCodecTest {

    @Test
    void matchesTheStandardCheckValue() {
        assertThat(Crc16.of("123456789")).isEqualTo("29B1");
    }

    @Test
    void matchesTheCentralBankExample() {
        assertThat(Crc16.of(PixCodeBuilder.BCB_EXAMPLE.substring(0, PixCodeBuilder.BCB_EXAMPLE.length() - 4)))
                .isEqualTo("1D3D");
    }

    @Test
    void readsItemsInOrder() {
        assertThat(TlvReader.read("000201" + "5303986"))
                .contains(java.util.List.of(new Tlv("00", "01"), new Tlv("53", "986")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0002", "00050123", "AB02xx", "0"})
    void refusesBrokenItems(String data) {
        assertThat(TlvReader.read(data)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"52998224725", "11144477735"})
    void acceptsValidCpfs(String cpf) {
        assertThat(TaxIds.isCpf(cpf)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"52998224724", "11111111111", "5299822472", "5299822472a"})
    void refusesInvalidCpfs(String cpf) {
        assertThat(TaxIds.isCpf(cpf)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"11222333000181", "12ABC34501DE35"})
    void acceptsNumericAndAlphanumericCnpjs(String cnpj) {
        assertThat(TaxIds.isCnpj(cnpj)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"11222333000182", "12ABC34501DE36", "00000000000000", "12abc34501de35", "12ABC34501DEAB"})
    void refusesInvalidCnpjs(String cnpj) {
        assertThat(TaxIds.isCnpj(cnpj)).isFalse();
    }
}
