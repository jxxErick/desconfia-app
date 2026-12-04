package br.dev.erick.scamradar.analysis.dto;

/** A file as the browser sent it: the name is only shown back, the type is found from the bytes. */
public record UploadedFile(String name, byte[] bytes) {

    public UploadedFile {
        bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }
}
