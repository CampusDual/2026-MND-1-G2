package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierLocationCreateRequestDto(
        @NotBlank(message = "La localizacion es obligatoria")
        @Size(max = 160, message = "La localizacion no puede superar 160 caracteres")
        String locationName
) {
}
