package br.dev.erick.scamradar.ai.dto;

/**
 * The AI switch as the guardian sees it: whether the server has a token (never the token itself), on or off, and how
 * much of today's limit was used.
 */
public record AiStatusResponse(boolean configured, boolean enabled, int usedToday, int dailyLimit, String model) {}
