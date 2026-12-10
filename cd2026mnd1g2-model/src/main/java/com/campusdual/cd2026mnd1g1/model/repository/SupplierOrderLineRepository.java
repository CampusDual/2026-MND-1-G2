package com.campusdual.cd2026mnd1g1.model.repository;

import com.campusdual.cd2026mnd1g1.model.entity.SupplierOrderLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierOrderLineRepository extends JpaRepository<SupplierOrderLineEntity, Long> {
    @Query("SELECT CASE WHEN COUNT(line) > 0 THEN true ELSE false END FROM SupplierOrderLineEntity line "
            + "WHERE line.product.productId = :productId "
            + "AND line.supplierOrder.status NOT IN :terminalStates")
    boolean existsInActiveOrder(@Param("productId") Long productId,
                                @Param("terminalStates") java.util.Collection<String> terminalStates);
}
