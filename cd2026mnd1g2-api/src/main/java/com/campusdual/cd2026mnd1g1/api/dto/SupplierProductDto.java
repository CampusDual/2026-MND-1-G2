package com.campusdual.cd2026mnd1g1.api.dto;

import java.math.BigDecimal;
import java.util.List;

public record SupplierProductDto(
        Long productId,
        String productName,
        String productType,
        Long supplierId,
        String supplierName,
        String contactPerson,
        String email,
        String phone,
        List<SupplierLocationDto> locations,
        BigDecimal unitPrice,
        String supplierReference,
        Boolean active
) {
}
