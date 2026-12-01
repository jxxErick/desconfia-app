package br.dev.erick.scamradar.analysis.spi;

/** A print, photo or PDF sent with the analysis; the type was already checked by its bytes. */
public record SubmittedFile(String name, String mediaType, byte[] bytes) {

    public SubmittedFile {
        bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }
}
