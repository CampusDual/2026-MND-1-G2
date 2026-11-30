package com.campusdual.cd2026mnd1g1.api.dto;

public record WorkerTaskProductDto(
        Long productId,
        String name,
        String stockType,
        Integer quantity
) {
}
