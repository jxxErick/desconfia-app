package br.dev.erick.scamradar.payment.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads EMV items: two-digit id, two-digit length, then the value. Templates are read again for their children. */
public final class TlvReader {

    private TlvReader() {}

    /** The items in order, or empty when a length runs past the end or an id/length is not numeric. */
    public static Optional<List<Tlv>> read(String data) {
        var items = new ArrayList<Tlv>();
        int index = 0;
        while (index < data.length()) {
            if (index + 4 > data.length()) {
                return Optional.empty();
            }
            String id = data.substring(index, index + 2);
            String length = data.substring(index + 2, index + 4);
            if (!isNumber(id) || !isNumber(length)) {
                return Optional.empty();
            }
            int start = index + 4;
            int end = start + Integer.parseInt(length);
            if (end > data.length()) {
                return Optional.empty();
            }
            items.add(new Tlv(id, data.substring(start, end)));
            index = end;
        }
        return Optional.of(List.copyOf(items));
    }

    private static boolean isNumber(String value) {
        return Character.isDigit(value.charAt(0)) && Character.isDigit(value.charAt(1));
    }

    /** One EMV item. */
    public record Tlv(String id, String value) {}
}
