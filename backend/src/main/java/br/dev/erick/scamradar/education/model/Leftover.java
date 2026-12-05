package br.dev.erick.scamradar.education.model;

/** Personal data still in a case card: the guardian cannot approve it until it is swapped for the placeholder. */
public enum Leftover {
    PHONE("um telefone", "[telefone]"),
    DOCUMENT("um CPF ou CNPJ", "[CPF]"),
    EMAIL("um e-mail", "[e-mail]"),
    PIX_CODE("um código Pix", "[código Pix]"),
    PIX_KEY("uma chave Pix", "[chave Pix]"),
    NUMBER("um número comprido", "[número]");

    private final String label;
    private final String placeholder;

    Leftover(String label, String placeholder) {
        this.label = label;
        this.placeholder = placeholder;
    }

    /** "um telefone", for "Ainda tem um telefone na carta". */
    public String label() {
        return label;
    }

    public String placeholder() {
        return placeholder;
    }
}
