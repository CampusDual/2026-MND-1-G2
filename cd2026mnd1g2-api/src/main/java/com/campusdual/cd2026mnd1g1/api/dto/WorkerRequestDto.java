package com.campusdual.cd2026mnd1g1.api.dto;

public record WorkerRequestDto(
        Long serviceRequestId,
        Integer cabinNumber,
        String itemName,
        Long subcategoryId,
        Integer quantity,
        String status
) {
}
