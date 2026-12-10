package com.campusdual.cd2026mnd1g1.api.dto;

public record SupplierAccountDto(
        Long supplierId,
        String username,
        boolean accountConfigured
) {
}
