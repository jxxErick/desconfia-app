package br.dev.erick.scamradar.analysis.spi;

/** Turns one kind of input (text, image, PDF) into text and decoded codes. One class per kind of input. */
public interface ContentExtractor {

    boolean supports(Submission submission);

    Extraction extract(Submission submission);
}
