package com.campusdual.cd2026mnd1g1.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SupplierOrderDto(
        Long orderId,
        Long supplierId,
        String supplierName,
        String status,
        LocalDateTime creationDate,
        LocalDate deliveryDate,
        LocalDateTime receivedAt,
        List<SupplierOrderLineDto> lines
) {
}
