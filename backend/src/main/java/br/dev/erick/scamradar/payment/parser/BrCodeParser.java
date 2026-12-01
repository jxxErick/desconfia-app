package br.dev.erick.scamradar.payment.parser;

import br.dev.erick.scamradar.payment.model.BrCode;
import br.dev.erick.scamradar.payment.model.Crc16;
import br.dev.erick.scamradar.payment.parser.TlvReader.Tlv;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Recognizes a Pix code: a BR Code whose receiver account template carries the GUI br.gov.bcb.pix. */
public final class BrCodeParser {

    private static final String PIX_GUI = "br.gov.bcb.pix";
    private static final String CRC_TAG = "6304";
    private static final int FIRST_ACCOUNT_ID = 26;
    private static final int LAST_ACCOUNT_ID = 51;

    private BrCodeParser() {}

    public static Optional<BrCode> parse(String pasted) {
        String payload = pasted.strip();
        if (!payload.startsWith("000201")) {
            return Optional.empty();
        }
        Optional<List<Tlv>> items = TlvReader.read(payload);
        if (items.isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> fields = firstOfEach(items.get());
        Optional<Map<String, String>> account = pixAccount(items.get());
        if (account.isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> additional = nested(fields.get("62")).orElse(Map.of());
        return Optional.of(new BrCode(
                payload,
                fields.get("01"),
                account.get().get("01"),
                account.get().get("02"),
                account.get().get("25"),
                fields.get("53"),
                fields.get("54"),
                fields.get("58"),
                fields.get("59"),
                fields.get("60"),
                additional.get("05"),
                crcAtTheEnd(payload, items.get()),
                Crc16.of(payload.length() >= 4 ? payload.substring(0, payload.length() - 4) : payload)));
    }

    private static Optional<Map<String, String>> pixAccount(List<Tlv> items) {
        for (Tlv item : items) {
            int id = Integer.parseInt(item.id());
            if (id >= FIRST_ACCOUNT_ID && id <= LAST_ACCOUNT_ID) {
                Optional<Map<String, String>> account = nested(item.value());
                if (account.isPresent()
                        && PIX_GUI.equalsIgnoreCase(account.get().get("00"))) {
                    return account;
                }
            }
        }
        return Optional.empty();
    }

    /** The CRC only counts when "6304" + 4 characters closes the payload. */
    private static @Nullable String crcAtTheEnd(String payload, List<Tlv> items) {
        Tlv last = items.get(items.size() - 1);
        boolean closesPayload =
                "63".equals(last.id()) && last.value().length() == 4 && payload.endsWith(CRC_TAG + last.value());
        return closesPayload ? last.value() : null;
    }

    private static Optional<Map<String, String>> nested(@Nullable String value) {
        if (value == null) {
            return Optional.empty();
        }
        return TlvReader.read(value).map(BrCodeParser::firstOfEach);
    }

    private static Map<String, String> firstOfEach(List<Tlv> items) {
        Map<String, String> fields = new HashMap<>();
        items.forEach(item -> fields.putIfAbsent(item.id(), item.value()));
        return fields;
    }
}
