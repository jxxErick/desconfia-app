package br.dev.erick.scamradar.analysis.dto;

import java.util.UUID;

/** 202 answer: the analysis runs in the background; follow it at /api/analyses/{id}/events. */
public record AnalysisCreated(UUID id) {}
