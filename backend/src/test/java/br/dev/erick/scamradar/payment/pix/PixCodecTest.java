package br.dev.erick.scamradar.payment.pix;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.payment.pix.TlvReader.Tlv;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** CRC16, EMV items and tax ids. */
class PixCodecTest {

    /** The static example of the Central Bank's BR Code manual. */
    static final String BCB_EXAMPLE = "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-426655440000"
            + "5204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D";

    @Test
    void matchesTheStandardCheckValue() {
        assertThat(Crc16.of("123456789")).isEqualTo("29B1");
    }

    @Test
    void matchesTheCentralBankExample() {
        assertThat(Crc16.of(BCB_EXAMPLE.substring(0, BCB_EXAMPLE.length() - 4))).isEqualTo("1D3D");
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
