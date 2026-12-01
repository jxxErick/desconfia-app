package br.dev.erick.scamradar.payment.model;

/** A labeled range [start, end) of the line. */
public record Segment(String label, int start, int end, SegmentRole role) {}
