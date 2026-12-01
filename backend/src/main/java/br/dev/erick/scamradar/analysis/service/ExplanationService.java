package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ExplanationRequest;
import br.dev.erick.scamradar.analysis.spi.ExplanationWriter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Asks the writers from the highest priority down; the template writer always answers. */
@Service
public class ExplanationService {

    private static final Logger log = LoggerFactory.getLogger(ExplanationService.class);

    private final List<ExplanationWriter> writers;

    public ExplanationService(List<ExplanationWriter> writers) {
        this.writers = writers.stream()
                .sorted(Comparator.comparingInt(ExplanationWriter::priority).reversed())
                .toList();
    }

    /** The quick explanation that never needs the network (shown with the verdict). */
    public Explanation fallback(ExplanationRequest request) {
        return new TemplateExplanationWriter().write(request).orElseThrow();
    }

    /** The best explanation available, possibly slow (the AI writer, when on). */
    public Explanation best(ExplanationRequest request) {
        for (ExplanationWriter writer : writers) {
            try {
                Optional<Explanation> explanation = writer.write(request);
                if (explanation.isPresent()) {
                    return explanation.get();
                }
            } catch (RuntimeException e) {
                log.warn(
                        "Explanation writer {} failed: {}",
                        writer.getClass().getSimpleName(),
                        e.getClass().getSimpleName());
            }
        }
        return fallback(request);
    }

    /** Whether a writer better than the template is installed. */
    public boolean hasBetterThanTemplate() {
        return writers.stream().anyMatch(writer -> writer.priority() > TemplateExplanationWriter.PRIORITY);
    }
}
