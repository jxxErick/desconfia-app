package br.dev.erick.scamradar.payment.boleto;

/** A labeled range [start, end) of the line. */
public record Segment(String label, int start, int end, SegmentRole role) {}
