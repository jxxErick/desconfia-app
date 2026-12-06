package br.dev.erick.scamradar.analysis;

import java.util.UUID;

/**
 * Published when retention erased the raw content of an analysis (RF44): whatever another module made from its text
 * goes too (education drops the draft quiz card).
 */
public record AnalysisPurged(UUID analysisId) {}
