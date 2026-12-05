package br.dev.erick.scamradar.education.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import org.jspecify.annotations.Nullable;

/** One card of education/quiz-cards.yml; {@code type} names the scam of the scam cards only. */
public record SeedCard(String key, boolean scam, @Nullable ScamType type, String text, String explanation) {}
