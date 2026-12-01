package br.dev.erick.scamradar.intake.extractor;

import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.Extraction;
import br.dev.erick.scamradar.analysis.spi.Submission;
import org.springframework.stereotype.Component;

/** Pasted or shared text goes to the evidence as it is (T2.2). Images and PDFs get their own extractors. */
@Component
public class PlainTextExtractor implements ContentExtractor {

    @Override
    public boolean supports(Submission submission) {
        return !submission.text().isBlank();
    }

    @Override
    public Extraction extract(Submission submission) {
        return Extraction.text(submission.text());
    }
}
