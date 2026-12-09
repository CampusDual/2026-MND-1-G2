package com.campusdual.cd2026mnd1g1.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductSupplierLinkRequestDto(
        @NotNull(message = "El proveedor es obligatorio")
        Long supplierId,
        @NotNull(message = "El precio unitario es obligatorio")
        @DecimalMin(value = "0.00", message = "El precio unitario no puede ser negativo")
        @Digits(integer = 10, fraction = 2, message = "El precio admite hasta dos decimales")
        BigDecimal unitPrice,
        @Size(max = 120, message = "La referencia del proveedor no puede superar 120 caracteres")
        String supplierReference
) {
}
