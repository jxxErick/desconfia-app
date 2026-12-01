package br.dev.erick.scamradar.payment.dto;

import br.dev.erick.scamradar.analysis.spi.Finding;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the Pix code really says (RF19): "you would pay R$ X to NAME in CITY", the key and whether the code was
 * tampered with.
 *
 * @param keyType CPF, CNPJ, PHONE, EMAIL or RANDOM; empty when the key is not valid
 * @param personalKey the key points to a person (CPF, phone, free e-mail)
 * @param dynamicHost for dynamic codes, the server that will answer with the real charge
 * @param problems plain-language issues (pt-BR)
 */
public record PixXray(
        boolean crcValid,
        @Nullable String crc,
        String expectedCrc,
        @Nullable String receiverName,
        @Nullable String receiverCity,
        @Nullable BigDecimal amount,
        @Nullable String key,
        @Nullable String keyType,
        @Nullable String keyLabel,
        boolean personalKey,
        @Nullable String txid,
        @Nullable String description,
        boolean dynamic,
        @Nullable String dynamicHost,
        boolean singleUse,
        List<String> problems)
        implements Finding {

    public static final String KIND = "PIX";

    @Override
    public String kind() {
        return KIND;
    }
}
