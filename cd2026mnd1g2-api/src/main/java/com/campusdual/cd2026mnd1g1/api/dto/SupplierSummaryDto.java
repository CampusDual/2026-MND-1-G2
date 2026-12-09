package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.List;

public record SupplierSummaryDto(
        List<SupplierDto> suppliers,
        long totalSuppliers,
        long totalLinkedProducts,
        long totalRelationships
) {
}
