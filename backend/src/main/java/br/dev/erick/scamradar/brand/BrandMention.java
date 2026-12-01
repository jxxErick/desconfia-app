package br.dev.erick.scamradar.brand;

/** A brand named in a text: which alias matched and where [start, end) in the original text. */
public record BrandMention(BrandInfo brand, String alias, int start, int end) {}
