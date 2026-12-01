package br.dev.erick.scamradar.payment.boleto;

/** A boleto recognized from pasted digits. */
public sealed interface ParsedBoleto {

    Source source();

    record BankSlip(BankSlipLine line, Source source) implements ParsedBoleto {}

    record Utility(UtilityLine line, Source source) implements ParsedBoleto {}
}
