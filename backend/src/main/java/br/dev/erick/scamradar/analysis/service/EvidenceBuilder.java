package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import br.dev.erick.scamradar.analysis.spi.Evidence;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Every extractor that understands the submission adds its text and codes; the result is one evidence. */
@Component
public class EvidenceBuilder {

    private static final Logger log = LoggerFactory.getLogger(EvidenceBuilder.class);
    private static final String BETWEEN_PARTS = "\n\n";

    private final List<ContentExtractor> extractors;

    public EvidenceBuilder(List<ContentExtractor> extractors) {
        this.extractors = List.copyOf(extractors);
    }

    public Evidence build(Submission submission) {
        var texts = new ArrayList<String>();
        var codes = new ArrayList<DecodedCode>();
        for (ContentExtractor extractor : extractors) {
            if (!extractor.supports(submission)) {
                continue;
            }
            try {
                Extraction extraction = extractor.extract(submission);
                if (!extraction.text().isBlank()) {
                    texts.add(extraction.text().strip());
                }
                codes.addAll(extraction.codes());
            } catch (RuntimeException e) {
                log.warn(
                        "Extractor {} failed: {}",
                        extractor.getClass().getSimpleName(),
                        e.getClass().getSimpleName());
            }
        }
        return Evidence.of(String.join(BETWEEN_PARTS, texts), codes);
    }
}
