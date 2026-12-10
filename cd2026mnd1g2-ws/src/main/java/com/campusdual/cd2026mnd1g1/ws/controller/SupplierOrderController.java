package com.campusdual.cd2026mnd1g1.ws.controller;

import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierNeedDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.service.SupplierOrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api")
public class SupplierOrderController {
    private final SupplierOrderService supplierOrderService;

    public SupplierOrderController(SupplierOrderService supplierOrderService) {
        this.supplierOrderService = supplierOrderService;
    }

    /** Registra o actualiza las credenciales de un proveedor; la contraseña nunca se devuelve. */
    @PutMapping("/suppliers/{supplierId}/account")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> provisionAccount(
            @PathVariable Long supplierId,
            @Valid @RequestBody SupplierAccountRequestDto request) {
        supplierOrderService.provisionSupplierAccount(supplierId, request);
        return ResponseEntity.noContent().build();
    }

    /** Consulta el nombre de usuario asignado sin exponer la contraseña almacenada. */
    @GetMapping("/suppliers/{supplierId}/account")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierAccountDto> getSupplierAccount(@PathVariable Long supplierId) {
        return ResponseEntity.ok(supplierOrderService.findSupplierAccount(supplierId));
    }

    /** Consulta las necesidades de reposición calculadas con el inventario actual. */
    @GetMapping("/supplier-orders/needs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SupplierNeedDto>> getNeeds() {
        return ResponseEntity.ok(supplierOrderService.findNeeds());
    }

    /** Consulta todas las órdenes para el panel administrativo. */
    @GetMapping("/supplier-orders")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SupplierOrderDto>> getOrders() {
        return ResponseEntity.ok(supplierOrderService.findAllOrders());
    }

    /** Crea una orden nueva con estado Pendiente y fecha de creación del servidor. */
    @PostMapping("/supplier-orders")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierOrderDto> createOrder(
            @Valid @RequestBody SupplierOrderCreateRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supplierOrderService.createOrder(request));
    }

    /** Permite al administrador actualizar el estado y la fecha de entrega. */
    @PatchMapping("/supplier-orders/{orderId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierOrderDto> updateOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody SupplierOrderUpdateRequestDto request) {
        return ResponseEntity.ok(supplierOrderService.updateOrder(orderId, request));
    }

    /** Confirma la recepción física de una orden y actualiza inventario e historial en una transacción. */
    @PostMapping("/supplier-orders/{orderId}/receive")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierOrderDto> receiveOrder(
            @PathVariable Long orderId,
            org.springframework.security.core.Authentication authentication) {
        return ResponseEntity.ok(supplierOrderService.receiveOrder(orderId, authentication.getName()));
    }

    /** Deshace la recepción de una orden y revierte el stock dentro de una transacción. */
    @PostMapping("/supplier-orders/{orderId}/undo-receipt")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierOrderDto> undoReceipt(
            @PathVariable Long orderId,
            org.springframework.security.core.Authentication authentication) {
        return ResponseEntity.ok(supplierOrderService.undoReceipt(orderId, authentication.getName()));
    }

    /** Recupera únicamente las órdenes de la cuenta autenticada del proveedor. */
    @GetMapping("/provider/orders")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<List<SupplierOrderDto>> getProviderOrders(
            org.springframework.security.core.Authentication authentication) {
        return ResponseEntity.ok(supplierOrderService.findProviderOrders(authentication.getName()));
    }

    /** Actualiza únicamente estado y fecha de entrega de una orden propia. */
    @PatchMapping("/provider/orders/{orderId}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<SupplierOrderDto> updateProviderOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody SupplierOrderUpdateRequestDto request,
            org.springframework.security.core.Authentication authentication) {
        return ResponseEntity.ok(supplierOrderService.updateProviderOrder(
                orderId, authentication.getName(), request));
    }
}
