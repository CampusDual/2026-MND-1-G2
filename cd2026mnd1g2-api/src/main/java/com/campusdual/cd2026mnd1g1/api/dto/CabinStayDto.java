package com.campusdual.cd2026mnd1g1.api.dto;

import java.time.LocalDateTime;

public record CabinStayDto(
        Long stayId,
        Long cabinId,
        Integer cabinNumber,
        String accessToken,
        LocalDateTime startedAt
) {
}
