package br.dev.erick.scamradar.payment.model;

import org.jspecify.annotations.Nullable;

/** Builds Pix codes with a correct CRC: {@code aPixCode().key("...").receiver("LOJA", "SAO PAULO").build()}. */
public final class PixCodeBuilder {

    /** The static example of the Central Bank's BR Code manual. */
    public static final String BCB_EXAMPLE = "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-426655440000"
            + "5204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D";

    private @Nullable String key = "123e4567-e12b-12d1-a456-426655440000";
    private @Nullable String url;
    private @Nullable String amount;
    private String name = "Fulano de Tal";
    private String city = "BRASILIA";
    private String txid = "***";
    private String currency = "986";
    private boolean singleUse;

    private PixCodeBuilder() {}

    public static PixCodeBuilder aPixCode() {
        return new PixCodeBuilder();
    }

    public PixCodeBuilder key(String key) {
        this.key = key;
        this.url = null;
        return this;
    }

    public PixCodeBuilder dynamic(String url) {
        this.url = url;
        this.key = null;
        this.singleUse = true;
        return this;
    }

    public PixCodeBuilder amount(String amount) {
        this.amount = amount;
        return this;
    }

    public PixCodeBuilder receiver(String name, String city) {
        this.name = name;
        this.city = city;
        return this;
    }

    public PixCodeBuilder currency(String code) {
        this.currency = code;
        return this;
    }

    public PixCodeBuilder txid(String txid) {
        this.txid = txid;
        return this;
    }

    public String build() {
        var account = new StringBuilder(item("00", "br.gov.bcb.pix"));
        if (key != null) {
            account.append(item("01", key));
        }
        if (url != null) {
            account.append(item("25", url));
        }
        var payload = new StringBuilder(item("00", "01"));
        if (singleUse) {
            payload.append(item("01", "12"));
        }
        payload.append(item("26", account.toString()))
                .append(item("52", "0000"))
                .append(item("53", currency));
        if (amount != null) {
            payload.append(item("54", amount));
        }
        payload.append(item("58", "BR"))
                .append(item("59", name))
                .append(item("60", city))
                .append(item("62", item("05", txid)))
                .append("6304");
        return payload + Crc16.of(payload.toString());
    }

    static String item(String id, String value) {
        return id + "%02d".formatted(value.length()) + value;
    }
}
