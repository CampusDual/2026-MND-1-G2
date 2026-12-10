package com.campusdual.cd2026mnd1g1.api.service;

import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierNeedDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderUpdateRequestDto;

import java.util.List;

public interface SupplierOrderService {
    /** Crea o reemplaza las credenciales de acceso del proveedor. */
    void provisionSupplierAccount(Long supplierId, SupplierAccountRequestDto request);
    /** Consulta el nombre de usuario y si el proveedor tiene acceso configurado. */
    SupplierAccountDto findSupplierAccount(Long supplierId);
    /** Crea una orden validada para un único proveedor. */
    SupplierOrderDto createOrder(SupplierOrderCreateRequestDto request);
    /** Recupera todas las órdenes para administración. */
    List<SupplierOrderDto> findAllOrders();
    /** Recupera órdenes pertenecientes a la cuenta autenticada. */
    List<SupplierOrderDto> findProviderOrders(String username);
    /** Actualiza estado y fecha de entrega de una orden propia. */
    SupplierOrderDto updateProviderOrder(Long orderId, String username, SupplierOrderUpdateRequestDto request);
    /** Actualiza estado y fecha de entrega desde administración. */
    SupplierOrderDto updateOrder(Long orderId, SupplierOrderUpdateRequestDto request);
    /** Confirma la recepción física de una orden y actualiza inventario e historial atómicamente. */
    SupplierOrderDto receiveOrder(Long orderId, String actorUsername);
    /** Revierte una recepción confirmada y devuelve la orden al estado Pendiente. */
    SupplierOrderDto undoReceipt(Long orderId, String actorUsername);
    /** Calcula necesidades a partir del stock persistido y las relaciones activas. */
    List<SupplierNeedDto> findNeeds();
}
