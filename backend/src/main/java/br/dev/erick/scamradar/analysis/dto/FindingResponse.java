package br.dev.erick.scamradar.analysis.dto;

import tools.jackson.databind.JsonNode;

/** An x-ray: the front picks the component by kind (BOLETO, PIX, LINK). */
public record FindingResponse(String kind, JsonNode payload) {}
