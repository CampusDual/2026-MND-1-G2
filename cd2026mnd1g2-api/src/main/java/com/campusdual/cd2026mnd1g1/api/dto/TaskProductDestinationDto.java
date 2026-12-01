package com.campusdual.cd2026mnd1g1.api.dto;

public record TaskProductDestinationDto(
        Long productId,
        Integer deliveredQuantity,
        Integer collectedQuantity,
        Integer laundryQuantity,
        Integer disposalQuantity
) {
}
