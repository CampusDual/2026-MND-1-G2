package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SupplierOrderUpdateRequestDto(
        @NotBlank @Size(max = 20) String status,
        LocalDate deliveryDate
) {
}
