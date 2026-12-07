package com.campusdual.cd2026mnd1g1.model.repository;

import com.campusdual.cd2026mnd1g1.model.entity.CabinStayEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface CabinStayRepository extends JpaRepository<CabinStayEntity, Long> {
    boolean existsByCabinCabinId(Long cabinId);

    boolean existsByCabinCabinIdAndEndedAtIsNull(Long cabinId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT stay FROM CabinStayEntity stay
            WHERE stay.cabin.cabinId = :cabinId AND stay.endedAt IS NULL
            """)
    Optional<CabinStayEntity> findActiveByCabinIdForUpdate(@Param("cabinId") Long cabinId);

    List<CabinStayEntity> findAllByCabinCabinIdAndEndedAtIsNull(Long cabinId);

    Optional<CabinStayEntity> findFirstByCabinCabinIdAndEndedAtIsNullOrderByStartedAtDesc(Long cabinId);

    Optional<CabinStayEntity> findByAccessTokenAndCabinActiveTrueAndEndedAtIsNull(String accessToken);

    boolean existsByAccessToken(String accessToken);
}
