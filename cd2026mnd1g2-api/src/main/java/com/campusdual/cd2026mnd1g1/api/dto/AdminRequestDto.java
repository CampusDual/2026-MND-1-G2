package com.campusdual.cd2026mnd1g1.api.dto;

import java.time.LocalDateTime;

public record AdminRequestDto(
        Long serviceRequestId,
        Integer cabinNumber,
        String categoryName,
        String categoryType,
        String itemName,
        String description,
        Integer quantity,
        String preferredDelivery,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long workerId,
        String workerName,
        String priority,
        String automaticPriority,
        Boolean priorityManuallyChanged,
        Integer attemptCount,
        Integer deliveredQuantity) {
}
