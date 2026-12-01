package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.util.UUID;

/** Published when an analysis gets its verdict (family asks the guardian for help; education collects cases). */
public record AnalysisCompleted(UUID analysisId, long userId, Verdict verdict, int score, ScamType scamType) {}
