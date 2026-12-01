package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.List;

public record TaskResolutionDto(
        Integer deliveredQuantity,
        Integer collectedQuantity,
        List<TaskProductDestinationDto> products,
        String idempotencyKey
) {
}
