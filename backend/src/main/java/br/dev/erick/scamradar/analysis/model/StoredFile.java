package br.dev.erick.scamradar.analysis.model;

/**
 * A file already written to the files volume.
 *
 * @param name as the person sent it (shown back, never used as a path)
 * @param path where the bytes are, relative to the files volume
 */
public record StoredFile(String name, FileType type, long size, String sha256, String path) {}
