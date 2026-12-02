package br.dev.erick.scamradar.family.model;

/** The one-tap answers of the guardian (RF33). */
public enum HelpAnswer {
    SCAM("É golpe"),
    SAFE("Pode seguir"),
    CALL_ME("Me liga");

    private final String label;

    HelpAnswer(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
