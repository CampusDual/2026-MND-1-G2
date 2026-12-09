package com.campusdual.cd2026mnd1g1.model.repository;

import com.campusdual.cd2026mnd1g1.model.entity.ProductSupplierEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductSupplierRepository extends JpaRepository<ProductSupplierEntity, Long> {
    List<ProductSupplierEntity> findAllBySupplierSupplierIdAndActiveTrueOrderByProductNameAsc(Long supplierId);

    List<ProductSupplierEntity> findAllByProductProductIdAndActiveTrueOrderBySupplierNameAsc(Long productId);

    Optional<ProductSupplierEntity> findByProductProductIdAndSupplierSupplierId(
            Long productId, Long supplierId);

    long countBySupplierSupplierIdAndActiveTrue(Long supplierId);

    long countByActiveTrue();

    @Query("SELECT COUNT(DISTINCT link.product.productId) FROM ProductSupplierEntity link WHERE link.active = true")
    long countDistinctActiveProducts();
}
