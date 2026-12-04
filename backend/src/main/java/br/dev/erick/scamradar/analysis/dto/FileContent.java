package br.dev.erick.scamradar.analysis.dto;

/** The bytes of a stored file, with what the response needs to show it. */
public record FileContent(String name, String mediaType, byte[] bytes) {

    public FileContent {
        bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }
}
