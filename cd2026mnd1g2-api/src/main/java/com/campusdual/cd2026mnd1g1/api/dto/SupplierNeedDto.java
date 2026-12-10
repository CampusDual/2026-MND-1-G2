package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.List;

public record SupplierNeedDto(
        Long productId,
        String productName,
        Integer currentStock,
        Integer minimumStock,
        Integer suggestedQuantity,
        boolean alreadyOrdered,
        List<SupplierOptionDto> suppliers
) {
    public record SupplierOptionDto(Long supplierId, String supplierName) {
    }
}
