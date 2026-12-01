package br.dev.erick.scamradar.payment.model;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** CRC16-CCITT-FALSE (polynomial 0x1021, initial 0xFFFF), the checksum at the end of every Pix code. */
public final class Crc16 {

    private static final int POLYNOMIAL = 0x1021;
    private static final int INITIAL = 0xFFFF;

    private Crc16() {}

    /** Four uppercase hex digits, as written after "6304". */
    public static String of(String payload) {
        int crc = INITIAL;
        for (byte b : payload.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ POLYNOMIAL : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return "%04X".formatted(crc).toUpperCase(Locale.ROOT);
    }
}
