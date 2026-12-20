package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

/**
 * Um campo inválido da requisição, listado na propriedade {@code errors} do
 * {@code ProblemDetail} das respostas 400 de validação (ADR-0011).
 * O valor enviado não é devolvido, porque pode ser sensível (ex.: senha).
 */
public record FieldErrorResponseModel(String field, String message) {
}
