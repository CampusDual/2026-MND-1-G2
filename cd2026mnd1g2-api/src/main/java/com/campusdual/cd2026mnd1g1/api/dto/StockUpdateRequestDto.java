package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.Set;

public record StockUpdateRequestDto(
        String name,
        String description,
        Integer minimumStock,
        Set<Long> subcategoryIds
) {
    public StockUpdateRequestDto(String name, String description, Integer minimumStock) {
        this(name, description, minimumStock, Set.of());
    }
}
