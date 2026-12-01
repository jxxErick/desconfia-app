package br.dev.erick.scamradar.analysis.spi;

import java.util.List;

/** What the user sent: pasted or shared text plus files. */
public record Submission(String text, List<SubmittedFile> files) {

    public Submission {
        files = List.copyOf(files);
    }

    public static Submission text(String text) {
        return new Submission(text, List.of());
    }
}
