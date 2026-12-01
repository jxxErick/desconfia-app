package br.dev.erick.scamradar.payment.model;

/** A participant of the Brazilian payment system, as listed by the Central Bank. */
public record Bank(String code, String ispb, String shortName, String fullName) {}
