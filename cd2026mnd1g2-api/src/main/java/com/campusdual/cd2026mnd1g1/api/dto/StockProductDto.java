package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.Set;

public record StockProductDto(
        Long productId,
        String name,
        String description,
        String stockType,
        Integer uds,
        Integer pendingOrderUnits,
        Integer warehouseUnits,
        Integer laundryUnits,
        Integer minimumStock,
        String status,
        Long subcategoryId,
        String subcategoryName,
        Set<Long> subcategoryIds,
        Integer laundryPendingUnits,
        Integer laundryWashingUnits,
        Integer laundryCleanUnits,
        Integer inUseUnits,
        Boolean active
) {
}
