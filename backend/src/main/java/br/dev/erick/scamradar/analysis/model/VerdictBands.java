package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.Verdict;

/** Where each verdict starts on the Golpômetro, in one place (RF10). */
public final class VerdictBands {

    public static final int SUSPICIOUS_FROM = 25;
    public static final int LIKELY_SCAM_FROM = 60;

    private VerdictBands() {}

    public static Verdict of(int score) {
        if (score >= LIKELY_SCAM_FROM) {
            return Verdict.LIKELY_SCAM;
        }
        return score >= SUSPICIOUS_FROM ? Verdict.SUSPICIOUS : Verdict.NO_SIGNS;
    }
}
