package com.campusdual.cd2026mnd1g1.api.dto;

import java.time.LocalDateTime;

public record CabinDto(
        Long cabinId,
        Integer cabinNumber,
        Integer pendingRequestCount,
        LocalDateTime latestRequestAt,
        String activeStayToken,
        Boolean hasActiveStay,
        Boolean active
) {
}
