package com.campusdual.cd2026mnd1g1.ws.controller;

import com.campusdual.cd2026mnd1g1.api.dto.SupplierDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierLocationCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierLocationDto;
import com.campusdual.cd2026mnd1g1.api.dto.ProductSupplierLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductsLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierSummaryDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierUpsertRequestDto;
import com.campusdual.cd2026mnd1g1.api.service.SupplierService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
public class SupplierController {
    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    /** Recupera los proveedores y los indicadores de actividad. */
    @GetMapping("/suppliers")
    public ResponseEntity<SupplierSummaryDto> getSuppliers() {
        return ResponseEntity.ok(supplierService.findSuppliers());
    }

    /** Recupera los datos de un proveedor. */
    @GetMapping("/suppliers/{supplierId}")
    public ResponseEntity<SupplierDto> getSupplier(@PathVariable Long supplierId) {
        return ResponseEntity.ok(supplierService.findSupplier(supplierId));
    }

    /** Crea un proveedor nuevo. */
    @PostMapping("/suppliers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierDto> createSupplier(@Valid @RequestBody SupplierUpsertRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supplierService.createSupplier(request));
    }

    /** Actualiza los datos generales de un proveedor. */
    @PutMapping("/suppliers/{supplierId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierDto> updateSupplier(
            @PathVariable Long supplierId,
            @Valid @RequestBody SupplierUpsertRequestDto request) {
        return ResponseEntity.ok(supplierService.updateSupplier(supplierId, request));
    }

    /** Añade una localizacion al proveedor. */
    @PostMapping("/suppliers/{supplierId}/locations")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierLocationDto> addLocation(
            @PathVariable Long supplierId,
            @Valid @RequestBody SupplierLocationCreateRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplierService.addLocation(supplierId, request));
    }

    /** Elimina una localizacion del proveedor. */
    @DeleteMapping("/suppliers/{supplierId}/locations/{locationId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> removeLocation(
            @PathVariable Long supplierId,
            @PathVariable Long locationId) {
        supplierService.removeLocation(supplierId, locationId);
        return ResponseEntity.noContent().build();
    }

    /** Recupera los productos vinculados a un proveedor. */
    @GetMapping("/suppliers/{supplierId}/products")
    public ResponseEntity<List<SupplierProductDto>> getSupplierProducts(@PathVariable Long supplierId) {
        return ResponseEntity.ok(supplierService.findSupplierProducts(supplierId));
    }

    /** Vincula varios productos de stock a un proveedor. */
    @PostMapping("/suppliers/{supplierId}/products")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SupplierProductDto>> linkProducts(
            @PathVariable Long supplierId,
            @Valid @RequestBody SupplierProductsLinkRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplierService.linkProducts(supplierId, request));
    }

    /** Actualiza el ultimo precio de compra de una relacion activa. */
    @PutMapping("/suppliers/{supplierId}/products/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierProductDto> updateProductLink(
            @PathVariable Long supplierId,
            @PathVariable Long productId,
            @Valid @RequestBody SupplierProductUpdateRequestDto request) {
        return ResponseEntity.ok(supplierService.updateProductLink(supplierId, productId, request));
    }

    /** Desvincula un producto sin eliminar los registros relacionados. */
    @DeleteMapping("/suppliers/{supplierId}/products/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> unlinkProduct(
            @PathVariable Long supplierId,
            @PathVariable Long productId) {
        supplierService.unlinkProduct(supplierId, productId);
        return ResponseEntity.noContent().build();
    }

    /** Recupera los proveedores asociados a un producto de stock. */
    @GetMapping("/stock/{productId}/suppliers")
    public ResponseEntity<List<SupplierProductDto>> getProductSuppliers(@PathVariable Long productId) {
        return ResponseEntity.ok(supplierService.findProductSuppliers(productId));
    }

    /** Vincula un proveedor a un producto mediante la relacion compartida. */
    @PostMapping("/stock/{productId}/suppliers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierProductDto> linkSupplier(
            @PathVariable Long productId,
            @Valid @RequestBody ProductSupplierLinkRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(supplierService.linkSupplier(productId, request));
    }

    /** Desvincula un proveedor del producto sin eliminar ambos registros. */
    @DeleteMapping("/stock/{productId}/suppliers/{supplierId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> unlinkSupplier(
            @PathVariable Long productId,
            @PathVariable Long supplierId) {
        supplierService.unlinkSupplier(productId, supplierId);
        return ResponseEntity.noContent().build();
    }
}
