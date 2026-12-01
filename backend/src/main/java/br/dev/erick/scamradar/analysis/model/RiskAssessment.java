package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;

/** The Golpômetro (0 to 100), the verdict it falls into and the scam that weighs the most. */
public record RiskAssessment(int score, Verdict verdict, ScamType scamType) {

    public RiskAssessment {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("score must be between 0 and 100");
        }
    }
}
