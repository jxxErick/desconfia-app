package br.dev.erick.scamradar.analysis.spi;

/** The scams the app knows how to explain (titles and advice live in the scam type catalog). */
public enum ScamType {
    FAKE_RELATIVE,
    ACCOUNT_TAKEOVER,
    PHISHING,
    FAKE_BANK_CALL,
    BOLETO_FRAUD,
    PIX_FRAUD,
    FAKE_DELIVERY_FEE,
    FAKE_PRIZE,
    EASY_MONEY,
    FAKE_STORE,
    FAKE_AGENCY,
    FAKE_LOAN,
    GENERIC;

    /**
     * Link, Pix and boleto are channels that many scams use; the pretext (fake relative, delivery fee, prize...) says
     * which scam it is, so the pretext names the scam when both appear.
     */
    public boolean isChannel() {
        return this == PHISHING || this == PIX_FRAUD || this == BOLETO_FRAUD;
    }
}
