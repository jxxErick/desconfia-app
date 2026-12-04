package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Span;
import br.dev.erick.scamradar.analysis.spi.Submission;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Every extractor that understands the submission adds its text and codes; the result is one evidence. Extractors
 * run side by side, each with a time limit: one that fails or hangs is left out and the others still count.
 */
@Component
public class EvidenceBuilder {

    private static final Logger log = LoggerFactory.getLogger(EvidenceBuilder.class);
    private static final String BETWEEN_PARTS = "\n\n";

    private final List<ContentExtractor> extractors;
    private final AnalysisProperties properties;
    private final AnalysisWorkers workers;

    public EvidenceBuilder(List<ContentExtractor> extractors, AnalysisProperties properties, AnalysisWorkers workers) {
        this.extractors = List.copyOf(extractors);
        this.properties = properties;
        this.workers = workers;
    }

    public Evidence build(Submission submission) {
        List<CompletableFuture<Extraction>> running = extractors.stream()
                .filter(extractor -> extractor.supports(submission))
                .map(extractor -> start(extractor, submission))
                .toList();
        var text = new StringBuilder();
        var codes = new ArrayList<DecodedCode>();
        var ocrSpans = new ArrayList<Span>();
        // joined in the extractors' order, so the typed message always comes first
        for (CompletableFuture<Extraction> extraction : running) {
            Extraction done = extraction.join();
            String part = done.text().strip();
            if (!part.isEmpty()) {
                if (!text.isEmpty()) {
                    text.append(BETWEEN_PARTS);
                }
                int start = text.length();
                text.append(part);
                if (done.readByOcr()) {
                    ocrSpans.add(new Span(start, text.length()));
                }
            }
            codes.addAll(done.codes());
        }
        return Evidence.of(text.toString(), codes, ocrSpans);
    }

    private CompletableFuture<Extraction> start(ContentExtractor extractor, Submission submission) {
        String name = extractor.getClass().getSimpleName();
        return CompletableFuture.supplyAsync(() -> extractor.extract(submission), workers.executor())
                .orTimeout(properties.extractionTimeout().toMillis(), TimeUnit.MILLISECONDS)
                .exceptionally(error -> {
                    Throwable cause =
                            error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                    if (cause instanceof TimeoutException) {
                        log.warn("Extractor {} timed out", name);
                    } else {
                        log.warn(
                                "Extractor {} failed: {}",
                                name,
                                cause.getClass().getSimpleName());
                    }
                    return new Extraction("", List.of());
                });
    }
}
