package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.Set;

public record StockCreateRequestDto(
        String name,
        String stockType,
        Integer initialUnits,
        Integer minimumStock,
        String description,
        Long subcategoryId,
        Set<Long> subcategoryIds,
        String idempotencyKey
) {
    public StockCreateRequestDto(
            String name,
            String stockType,
            Integer initialUnits,
            Integer minimumStock,
            String description,
            Long subcategoryId,
            String idempotencyKey) {
        this(name, stockType, initialUnits, minimumStock, description, subcategoryId, Set.of(), idempotencyKey);
    }
}
