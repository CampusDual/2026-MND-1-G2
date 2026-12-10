package com.campusdual.cd2026mnd1g1.api.service;

import com.campusdual.cd2026mnd1g1.api.dto.StockSummaryDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.LaundryMoveDto;

import java.util.List;

public interface StockService {

    StockSummaryDto findStock();

    StockProductDto createProduct(StockCreateRequestDto request, String actorUsername);

    StockProductDto updateProduct(Long productId, StockUpdateRequestDto request);

    List<StockMovementDto> findMovements(Long productId);

    StockMovementDto createMovement(
            Long productId,
            StockMovementCreateRequestDto request,
            String actorUsername,
            Long workerId);

    /** Registra en una transacción la entrada de stock originada por la recepción de un pedido. */
    StockMovementDto recordSupplierOrderReceipt(
            Long orderId,
            Long productId,
            Integer quantity,
            String actorUsername);

    /** Revierte en una transacción la entrada de stock originada por la recepción de un pedido. */
    StockMovementDto reverseSupplierOrderReceipt(
            Long orderId,
            Long productId,
            Integer quantity,
            String actorUsername);

    default StockMovementDto createMovement(
            Long productId,
            StockMovementCreateRequestDto request,
            String actorUsername) {
        return createMovement(productId, request, actorUsername, null);
    }

    void recordRequestConsumption(
            Long subcategoryId,
            Integer quantity,
            Long serviceRequestId,
            String actorUsername,
            Long workerId);

    void validateSubcategory(Long subcategoryId);

    StockProductDto moveLaundry(LaundryMoveDto request, String actorUsername);
}
