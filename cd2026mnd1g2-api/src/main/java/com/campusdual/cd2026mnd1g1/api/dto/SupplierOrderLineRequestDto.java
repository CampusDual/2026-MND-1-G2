package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SupplierOrderLineRequestDto(
        @NotNull @Positive Long productId,
        @NotNull @Positive Integer quantity
) {
}
