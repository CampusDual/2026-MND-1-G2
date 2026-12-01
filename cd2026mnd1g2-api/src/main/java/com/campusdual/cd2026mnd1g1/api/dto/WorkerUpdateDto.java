package com.campusdual.cd2026mnd1g1.api.dto;

public record WorkerUpdateDto(
        String name,
        String password,
        String department,
        Boolean active
) {
}
