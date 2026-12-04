package br.dev.erick.scamradar.payment.model;

/** A boleto recognized from pasted digits or read from its bars. */
public sealed interface ParsedBoleto {

    Source source();

    /** The 44 digits the bars of this boleto carry. */
    Barcode barcode();

    /** Every check digit adds up. */
    boolean addsUp();

    record BankSlip(BankSlipLine line, Source source) implements ParsedBoleto {

        @Override
        public Barcode barcode() {
            return line.toBarcode();
        }

        @Override
        public boolean addsUp() {
            return line.checks().stream().allMatch(DigitCheck::ok);
        }
    }

    record Utility(UtilityLine line, Source source) implements ParsedBoleto {

        @Override
        public Barcode barcode() {
            return line.toBarcode();
        }

        @Override
        public boolean addsUp() {
            return line.checks().stream().allMatch(DigitCheck::ok);
        }
    }
}
