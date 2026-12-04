package br.dev.erick.scamradar.analysis.spi;

import java.util.Optional;

/** Turns one kind of input (text, image, PDF) into text and decoded codes. One class per kind of input. */
public interface ContentExtractor {

    boolean supports(Submission submission);

    Extraction extract(Submission submission);

    /**
     * Looks at an uploaded file before the analysis starts, so the person hears at once what is wrong with it (a PDF
     * with a password, too many pages). Empty when the file is fine or is not this extractor's kind.
     */
    default Optional<String> problemWith(SubmittedFile file) {
        return Optional.empty();
    }
}
