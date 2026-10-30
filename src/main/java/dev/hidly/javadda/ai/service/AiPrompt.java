package dev.hidly.javadda.ai.service;

import tools.jackson.databind.JsonNode;

/**
 * AI에 보내는 요청 하나예요. 답은 schema(JSON Schema)를 따르는 JSON으로만 받아요.
 *
 * @param purpose    기록용 이름(resume, report 등)
 * @param system     역할과 규칙
 * @param user       이번에 읽을 자료
 * @param schemaName 스키마 이름(영문, 밑줄)
 * @param schema     답의 모양. 모든 속성은 required이고 additionalProperties는 false예요
 * @param maxTokens  답의 최대 토큰
 */
public record AiPrompt(String purpose, String system, String user, String schemaName, JsonNode schema, int maxTokens) {
}
