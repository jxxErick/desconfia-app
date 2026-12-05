package br.dev.erick.scamradar.ai.model;

/** What a program left when it ended. */
public record CommandResult(int exitCode, String stdout, String stderr) {}
