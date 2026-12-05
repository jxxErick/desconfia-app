package br.dev.erick.scamradar.analysis.spi;

/** One independent check. A new check is a new @Component; the pipeline never changes (open/closed). */
public interface SignalDetector {

    /** Stable id, e.g. "PIX_RECEIVER_MISMATCH". */
    String id();

    /** Gets a longer timeout and counts as "not checked" when the network is down. */
    default boolean requiresNetwork() {
        return false;
    }

    /**
     * Sends the text to the AI (RF28). Such a check runs after the first verdict, with a long timeout of its own, so
     * the screen never waits for it (RNF02); the analysis is marked as seen by the AI before it starts (RF30).
     */
    default boolean usesAi() {
        return false;
    }

    /** Cheap pre-check, e.g. "the text has links". */
    boolean supports(Evidence evidence);

    /** Never null and never throws on odd input: {@link Detection#nothing()} when clean. */
    Detection detect(Evidence evidence);
}
