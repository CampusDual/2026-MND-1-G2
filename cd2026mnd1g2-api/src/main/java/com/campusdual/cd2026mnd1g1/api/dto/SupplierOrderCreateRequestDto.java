package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SupplierOrderCreateRequestDto(
        @NotNull @Positive Long supplierId,
        @NotEmpty @Size(max = 100) List<@Valid SupplierOrderLineRequestDto> lines
) {
}
