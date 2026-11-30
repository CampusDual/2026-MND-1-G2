package com.campusdual.cd2026mnd1g1.api.dto;

public record LaundryMoveDto(
        Long productId,
        String fromState,
        String toState,
        Integer quantity,
        String idempotencyKey,
        String reason
) {
}
