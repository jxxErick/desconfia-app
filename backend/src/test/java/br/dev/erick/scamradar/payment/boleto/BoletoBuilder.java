package br.dev.erick.scamradar.payment.boleto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Builds valid bank slips for tests: {@code aBoleto().bank("341").amount("150.00").build()}. */
public final class BoletoBuilder {

    private String bank = "341";
    private BigDecimal amount = new BigDecimal("150.00");
    private @org.jspecify.annotations.Nullable LocalDate dueDate = LocalDate.of(2026, 12, 4);
    private String freeField = "1790001043510047910201500";

    private BoletoBuilder() {}

    public static BoletoBuilder aBoleto() {
        return new BoletoBuilder();
    }

    public BoletoBuilder bank(String code) {
        this.bank = code;
        return this;
    }

    public BoletoBuilder amount(String reais) {
        this.amount = new BigDecimal(reais);
        return this;
    }

    public BoletoBuilder dueDate(LocalDate date) {
        this.dueDate = date;
        return this;
    }

    public BoletoBuilder noDueDate() {
        this.dueDate = null;
        return this;
    }

    public BoletoBuilder freeField(String digits) {
        this.freeField = digits;
        return this;
    }

    public Barcode barcode() {
        String factor = dueDate == null ? "0000" : "%04d".formatted(DueDateFactor.of(dueDate));
        String cents = "%010d".formatted(amount.movePointRight(2).longValueExact());
        String withoutCheckDigit = bank + "9" + factor + cents + freeField;
        int checkDigit = CheckDigits.mod11BankSlip(withoutCheckDigit);
        return new Barcode(withoutCheckDigit.substring(0, 4) + checkDigit + withoutCheckDigit.substring(4));
    }

    public BankSlipLine build() {
        return BankSlipLine.fromBarcode(barcode());
    }
}
