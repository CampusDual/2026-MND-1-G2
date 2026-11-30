package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.List;

public record WorkerRequestDto(
        Long serviceRequestId,
        Integer cabinNumber,
        String itemName,
        Long subcategoryId,
        Integer quantity,
        Integer deliveredQuantity,
        String priority,
        Integer attemptCount,
        String cannotCompleteReason,
        String status,
        List<WorkerTaskProductDto> products
) {
}
