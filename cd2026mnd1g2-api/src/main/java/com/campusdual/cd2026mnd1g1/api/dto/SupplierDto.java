package com.campusdual.cd2026mnd1g1.api.dto;

import java.util.List;

public record SupplierDto(
        Long supplierId,
        String name,
        String email,
        String phone,
        String contactPerson,
        Boolean active,
        List<SupplierLocationDto> locations,
        long productCount
) {
}
