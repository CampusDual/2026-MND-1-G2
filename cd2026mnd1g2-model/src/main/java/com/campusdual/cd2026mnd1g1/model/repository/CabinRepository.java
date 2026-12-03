package com.campusdual.cd2026mnd1g1.model.repository;

import com.campusdual.cd2026mnd1g1.model.entity.CabinEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface CabinRepository extends JpaRepository<CabinEntity, Long> {
    List<CabinEntity> findAllByActiveTrueOrderByCabinNumberAsc();

    Optional<CabinEntity> findByCabinNumber(Integer cabinNumber);

    boolean existsByCabinNumber(Integer cabinNumber);

    boolean existsByCabinNumberAndCabinIdNot(Integer cabinNumber, Long cabinId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT cabin FROM CabinEntity cabin WHERE cabin.cabinId = :cabinId")
    Optional<CabinEntity> findByIdForUpdate(@Param("cabinId") Long cabinId);
}
