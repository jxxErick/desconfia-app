package br.dev.erick.scamradar.analysis.spi;

/** Never "safe": at best, no sign of a scam was found (RF10). */
public enum Verdict {
    NO_SIGNS,
    SUSPICIOUS,
    LIKELY_SCAM,
    INCONCLUSIVE
}
