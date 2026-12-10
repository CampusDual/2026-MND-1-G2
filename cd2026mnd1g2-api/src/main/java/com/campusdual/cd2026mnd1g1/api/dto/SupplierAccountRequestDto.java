package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SupplierAccountRequestDto(
        @NotBlank @Size(max = 80) @Pattern(regexp = "^[^\\s:]+$") String username,
        @NotBlank @Size(min = 8, max = 120) String password
) {
}
