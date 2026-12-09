package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SupplierProductsLinkRequestDto(
        @NotEmpty(message = "Debe seleccionarse al menos un producto")
        List<@Valid SupplierProductLinkRequestDto> products
) {
}
