package br.dev.erick.scamradar.ai.model;

import java.util.Locale;

/** The model's effort level, as the CLI takes it. */
public enum AiEffort {
    LOW,
    MEDIUM;

    public String cliValue() {
        return name().toLowerCase(Locale.ROOT);
    }
}
