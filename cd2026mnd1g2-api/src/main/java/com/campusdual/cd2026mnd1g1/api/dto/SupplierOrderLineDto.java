package com.campusdual.cd2026mnd1g1.api.dto;

public record SupplierOrderLineDto(
        Long productId,
        String productName,
        Integer quantity
) {
}
