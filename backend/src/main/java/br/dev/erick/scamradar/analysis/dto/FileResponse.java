package br.dev.erick.scamradar.analysis.dto;

/** A print, photo or PDF of the analysis; the bytes come from /api/analyses/{id}/files/{fileId}. */
public record FileResponse(long id, String name, String mediaType, long size) {}
