package br.dev.erick.scamradar.payment.model;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/**
 * The fields of a Pix "copia e cola" / QR code (BR Code, EMV standard). Ids: 01 initiation method, 26 receiver account
 * (00 GUI, 01 key, 02 description, 25 dynamic URL), 53 currency, 54 amount, 58 country, 59 name, 60 city, 62/05 txid,
 * 63 CRC.
 */
public record BrCode(
        String payload,
        @Nullable String initiationMethod,
        @Nullable String key,
        @Nullable String description,
        @Nullable String url,
        @Nullable String currency,
        @Nullable String amount,
        @Nullable String country,
        @Nullable String receiverName,
        @Nullable String receiverCity,
        @Nullable String txid,
        @Nullable String crc,
        String expectedCrc) {

    public boolean crcValid() {
        return expectedCrc.equalsIgnoreCase(crc);
    }

    public boolean isDynamic() {
        return url != null;
    }

    /** "12" = the code can be paid only once. */
    public boolean isSingleUse() {
        return "12".equals(initiationMethod);
    }

    public @Nullable BigDecimal amountValue() {
        if (amount == null) {
            return null;
        }
        try {
            return new BigDecimal(amount);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
