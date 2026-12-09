package com.campusdual.cd2026mnd1g1.api.service;

import com.campusdual.cd2026mnd1g1.api.dto.SupplierDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierLocationCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierLocationDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.ProductSupplierLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductsLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierSummaryDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierUpsertRequestDto;

import java.util.List;

public interface SupplierService {

    /** Recupera los proveedores y los indicadores de sus relaciones activas. */
    SupplierSummaryDto findSuppliers();

    /** Recupera la ficha completa de un proveedor. */
    SupplierDto findSupplier(Long supplierId);

    /** Crea un proveedor sin localizaciones ni productos vinculados. */
    SupplierDto createSupplier(SupplierUpsertRequestDto request);

    /** Actualiza los datos generales de un proveedor. */
    SupplierDto updateSupplier(Long supplierId, SupplierUpsertRequestDto request);

    /** Añade una localizacion independiente al proveedor. */
    SupplierLocationDto addLocation(Long supplierId, SupplierLocationCreateRequestDto request);

    /** Elimina una localizacion sin afectar al proveedor ni a sus relaciones. */
    void removeLocation(Long supplierId, Long locationId);

    /** Recupera las relaciones activas de un proveedor. */
    List<SupplierProductDto> findSupplierProducts(Long supplierId);

    /** Vincula uno o varios productos existentes con un proveedor. */
    List<SupplierProductDto> linkProducts(Long supplierId, SupplierProductsLinkRequestDto request);

    /** Recupera los proveedores vinculados activamente a un producto. */
    List<SupplierProductDto> findProductSuppliers(Long productId);

    /** Vincula un producto existente con un proveedor mediante la relacion compartida. */
    SupplierProductDto linkSupplier(Long productId, ProductSupplierLinkRequestDto request);

    /** Actualiza el ultimo precio unitario y la referencia de una relacion activa. */
    SupplierProductDto updateProductLink(Long supplierId, Long productId, SupplierProductUpdateRequestDto request);

    /** Desactiva una relacion sin eliminar el producto ni el proveedor. */
    void unlinkProduct(Long supplierId, Long productId);

    /** Desactiva una relacion sin eliminar el producto ni el proveedor. */
    void unlinkSupplier(Long productId, Long supplierId);
}
