package com.campusdual.cd2026mnd1g1.model.service;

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
import com.campusdual.cd2026mnd1g1.model.entity.ProductSupplierEntity;
import com.campusdual.cd2026mnd1g1.model.entity.StockEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierEntity;
import com.campusdual.cd2026mnd1g1.model.entity.SupplierLocationEntity;
import com.campusdual.cd2026mnd1g1.model.exception.StockProductNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierConflictException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierLocationNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierLinkNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierNotFoundException;
import com.campusdual.cd2026mnd1g1.model.repository.ProductSupplierRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierLocationRepository;
import com.campusdual.cd2026mnd1g1.model.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional
public class SupplierServiceImpl implements SupplierService {
    private final SupplierRepository supplierRepository;
    private final SupplierLocationRepository locationRepository;
    private final ProductSupplierRepository productSupplierRepository;
    private final StockRepository stockRepository;

    public SupplierServiceImpl(
            SupplierRepository supplierRepository,
            SupplierLocationRepository locationRepository,
            ProductSupplierRepository productSupplierRepository,
            StockRepository stockRepository) {
        this.supplierRepository = supplierRepository;
        this.locationRepository = locationRepository;
        this.productSupplierRepository = productSupplierRepository;
        this.stockRepository = stockRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierSummaryDto findSuppliers() {
        List<SupplierDto> suppliers = supplierRepository.findAllByOrderByNameAsc().stream()
                .map(this::mapSupplier)
                .toList();
        return new SupplierSummaryDto(
                suppliers,
                supplierRepository.count(),
                productSupplierRepository.countDistinctActiveProducts(),
                productSupplierRepository.countByActiveTrue());
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierDto findSupplier(Long supplierId) {
        return mapSupplier(findSupplierEntity(supplierId));
    }

    @Override
    public SupplierDto createSupplier(SupplierUpsertRequestDto request) {
        validateSupplierRequest(request);
        SupplierEntity supplier = new SupplierEntity();
        applySupplierRequest(supplier, request);
        supplier.setActive(request.active() == null || request.active());
        return mapSupplier(supplierRepository.saveAndFlush(supplier));
    }

    @Override
    public SupplierDto updateSupplier(Long supplierId, SupplierUpsertRequestDto request) {
        validateSupplierRequest(request);
        SupplierEntity supplier = findSupplierEntity(supplierId);
        applySupplierRequest(supplier, request);
        if (request.active() != null) {
            supplier.setActive(request.active());
        }
        return mapSupplier(supplierRepository.save(supplier));
    }

    @Override
    public SupplierLocationDto addLocation(Long supplierId, SupplierLocationCreateRequestDto request) {
        validateId(supplierId, "El id del proveedor");
        if (request == null || request.locationName() == null || request.locationName().isBlank()) {
            throw new IllegalArgumentException("La localizacion es obligatoria");
        }
        SupplierEntity supplier = findSupplierEntity(supplierId);
        boolean locationExists = supplier.getLocations().stream()
                .anyMatch(location -> location.getLocationName().equalsIgnoreCase(request.locationName().trim()));
        if (locationExists) {
            throw new SupplierConflictException("El proveedor ya tiene registrada esa localizacion");
        }
        SupplierLocationEntity location = new SupplierLocationEntity();
        location.setSupplier(supplier);
        location.setLocationName(request.locationName().trim());
        supplier.getLocations().add(location);
        locationRepository.saveAndFlush(location);
        return mapLocation(location);
    }

    @Override
    public void removeLocation(Long supplierId, Long locationId) {
        SupplierEntity supplier = findSupplierEntity(supplierId);
        SupplierLocationEntity location = supplier.getLocations().stream()
                .filter(row -> Objects.equals(row.getLocationId(), locationId))
                .findFirst()
                .orElseThrow(() -> new SupplierLocationNotFoundException(locationId));
        supplier.getLocations().remove(location);
        supplierRepository.save(supplier);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierProductDto> findSupplierProducts(Long supplierId) {
        findSupplierEntity(supplierId);
        return productSupplierRepository
                .findAllBySupplierSupplierIdAndActiveTrueOrderByProductNameAsc(supplierId)
                .stream()
                .map(this::mapProductSupplier)
                .toList();
    }

    @Override
    public List<SupplierProductDto> linkProducts(Long supplierId, SupplierProductsLinkRequestDto request) {
        validateId(supplierId, "El id del proveedor");
        if (request == null || request.products() == null || request.products().isEmpty()) {
            throw new IllegalArgumentException("Debe seleccionarse al menos un producto");
        }
        HashSet<Long> productIds = new HashSet<>();
        for (SupplierProductLinkRequestDto productRequest : request.products()) {
            validateLinkRequest(productRequest);
            if (!productIds.add(productRequest.productId())) {
                throw new SupplierConflictException("El producto aparece mas de una vez en la solicitud");
            }
        }
        SupplierEntity supplier = findSupplierEntity(supplierId);
        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new SupplierConflictException("No se pueden vincular productos a un proveedor inactivo");
        }
        request.products().forEach(productRequest -> linkProduct(supplier, productRequest));
        return findSupplierProducts(supplierId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierProductDto> findProductSuppliers(Long productId) {
        findProductEntity(productId);
        return productSupplierRepository
                .findAllByProductProductIdAndActiveTrueOrderBySupplierNameAsc(productId)
                .stream()
                .map(this::mapProductSupplier)
                .toList();
    }

    @Override
    public SupplierProductDto linkSupplier(Long productId, ProductSupplierLinkRequestDto request) {
        validateId(productId, "El id del producto");
        validateLinkRequest(request);
        findProductEntity(productId);
        SupplierEntity supplier = findSupplierEntity(request.supplierId());
        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new SupplierConflictException("No se pueden vincular productos a un proveedor inactivo");
        }
        ProductSupplierEntity link = linkProduct(
                supplier,
                new SupplierProductLinkRequestDto(productId, request.unitPrice(), request.supplierReference()));
        return mapProductSupplier(link);
    }

    @Override
    public SupplierProductDto updateProductLink(
            Long supplierId,
            Long productId,
            SupplierProductUpdateRequestDto request) {
        validateId(supplierId, "El id del proveedor");
        validateId(productId, "El id del producto");
        if (request == null || request.unitPrice() == null
                || request.unitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio unitario no puede ser negativo");
        }
        ProductSupplierEntity link = productSupplierRepository
                .findByProductProductIdAndSupplierSupplierId(productId, supplierId)
                .filter(row -> Boolean.TRUE.equals(row.getActive()))
                .orElseThrow(() -> new SupplierLinkNotFoundException(supplierId, productId));
        link.setUnitPrice(request.unitPrice());
        link.setSupplierReference(normalizeOptional(request.supplierReference()));
        return mapProductSupplier(productSupplierRepository.save(link));
    }

    @Override
    public void unlinkProduct(Long supplierId, Long productId) {
        unlink(supplierId, productId);
    }

    @Override
    public void unlinkSupplier(Long productId, Long supplierId) {
        unlink(supplierId, productId);
    }

    private ProductSupplierEntity linkProduct(
            SupplierEntity supplier,
            SupplierProductLinkRequestDto request) {
        StockEntity product = findProductEntity(request.productId());
        Optional<ProductSupplierEntity> existing = productSupplierRepository
                .findByProductProductIdAndSupplierSupplierId(request.productId(), supplier.getSupplierId());
        if (existing.filter(row -> Boolean.TRUE.equals(row.getActive())).isPresent()) {
            throw new SupplierConflictException("El producto ya esta vinculado a este proveedor");
        }
        ProductSupplierEntity link = existing.orElseGet(ProductSupplierEntity::new);
        link.setProduct(product);
        link.setSupplier(supplier);
        link.setUnitPrice(request.unitPrice());
        link.setSupplierReference(normalizeOptional(request.supplierReference()));
        link.setActive(true);
        return productSupplierRepository.save(link);
    }

    private void unlink(Long supplierId, Long productId) {
        validateId(supplierId, "El id del proveedor");
        validateId(productId, "El id del producto");
        ProductSupplierEntity link = productSupplierRepository
                .findByProductProductIdAndSupplierSupplierId(productId, supplierId)
                .filter(row -> Boolean.TRUE.equals(row.getActive()))
                .orElseThrow(() -> new SupplierLinkNotFoundException(supplierId, productId));
        link.setActive(false);
        productSupplierRepository.save(link);
    }

    private SupplierEntity findSupplierEntity(Long supplierId) {
        validateId(supplierId, "El id del proveedor");
        return supplierRepository.findById(supplierId)
                .orElseThrow(() -> new SupplierNotFoundException(supplierId));
    }

    private StockEntity findProductEntity(Long productId) {
        validateId(productId, "El id del producto");
        StockEntity product = stockRepository.findById(productId)
                .orElseThrow(() -> new StockProductNotFoundException(productId));
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new SupplierConflictException("No se pueden vincular productos de stock inactivos");
        }
        return product;
    }

    private SupplierDto mapSupplier(SupplierEntity supplier) {
        List<SupplierLocationDto> locations = supplier.getLocations().stream()
                .map(this::mapLocation)
                .toList();
        return new SupplierDto(
                supplier.getSupplierId(),
                supplier.getName(),
                supplier.getEmail(),
                supplier.getPhone(),
                supplier.getContactPerson(),
                supplier.getActive(),
                locations,
                productSupplierRepository.countBySupplierSupplierIdAndActiveTrue(supplier.getSupplierId()));
    }

    private SupplierLocationDto mapLocation(SupplierLocationEntity location) {
        return new SupplierLocationDto(location.getLocationId(), location.getLocationName());
    }

    private SupplierProductDto mapProductSupplier(ProductSupplierEntity link) {
        SupplierEntity supplier = link.getSupplier();
        return new SupplierProductDto(
                link.getProduct().getProductId(),
                link.getProduct().getName(),
                link.getProduct().getStockType(),
                supplier.getSupplierId(),
                supplier.getName(),
                supplier.getContactPerson(),
                supplier.getEmail(),
                supplier.getPhone(),
                supplier.getLocations().stream().map(this::mapLocation).toList(),
                link.getUnitPrice(),
                link.getSupplierReference(),
                link.getActive());
    }

    private void applySupplierRequest(SupplierEntity supplier, SupplierUpsertRequestDto request) {
        supplier.setName(request.name().trim());
        supplier.setEmail(normalizeOptional(request.email()));
        supplier.setPhone(normalizeOptional(request.phone()));
        supplier.setContactPerson(normalizeOptional(request.contactPerson()));
    }

    private void validateSupplierRequest(SupplierUpsertRequestDto request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("El nombre comercial del proveedor es obligatorio");
        }
    }

    private void validateLinkRequest(SupplierProductLinkRequestDto request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos de la vinculacion son obligatorios");
        }
        validateId(request.productId(), "El id del producto");
        if (request.unitPrice() == null || request.unitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio unitario no puede ser negativo");
        }
    }

    private void validateLinkRequest(ProductSupplierLinkRequestDto request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos de la vinculacion son obligatorios");
        }
        validateId(request.supplierId(), "El id del proveedor");
        if (request.unitPrice() == null || request.unitPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio unitario no puede ser negativo");
        }
    }

    private void validateId(Long id, String label) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(label + " debe ser mayor que cero");
        }
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
