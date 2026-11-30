package com.campusdual.cd2026mnd1g1.api.dto;

public record TaskAttemptDto(
        String reason,
        String comment,
        Boolean resolved,
        String idempotencyKey
) {
}
