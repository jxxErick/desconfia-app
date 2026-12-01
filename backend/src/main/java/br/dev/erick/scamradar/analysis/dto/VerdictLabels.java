package br.dev.erick.scamradar.analysis.dto;

import br.dev.erick.scamradar.analysis.spi.Verdict;
import org.jspecify.annotations.Nullable;

/** What each verdict says on the screen. Never "safe" (RF10). */
public final class VerdictLabels {

    private VerdictLabels() {}

    public static @Nullable String of(@Nullable Verdict verdict) {
        if (verdict == null) {
            return null;
        }
        return switch (verdict) {
            case NO_SIGNS -> "Nenhum sinal de golpe encontrado";
            case SUSPICIOUS -> "Suspeito";
            case LIKELY_SCAM -> "Golpe provável";
            case INCONCLUSIVE -> "Não deu para analisar";
        };
    }
}
