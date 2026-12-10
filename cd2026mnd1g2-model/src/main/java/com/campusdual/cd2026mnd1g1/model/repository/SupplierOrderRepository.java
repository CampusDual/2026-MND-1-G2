package com.campusdual.cd2026mnd1g1.model.repository;

import com.campusdual.cd2026mnd1g1.model.entity.SupplierOrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SupplierOrderRepository extends JpaRepository<SupplierOrderEntity, Long> {
    List<SupplierOrderEntity> findAllByOrderByCreationDateDescOrderIdDesc();
    List<SupplierOrderEntity> findAllBySupplierSupplierIdOrderByCreationDateDescOrderIdDesc(Long supplierId);

    @Query("SELECT DISTINCT o FROM SupplierOrderEntity o JOIN FETCH o.supplier "
            + "LEFT JOIN FETCH o.lines l LEFT JOIN FETCH l.product WHERE o.orderId = :orderId")
    Optional<SupplierOrderEntity> findDetailedById(@Param("orderId") Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM SupplierOrderEntity o WHERE o.orderId = :orderId")
    Optional<SupplierOrderEntity> findByIdForUpdate(@Param("orderId") Long orderId);
}
