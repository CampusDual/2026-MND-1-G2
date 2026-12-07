package com.campusdual.cd2026mnd1g1.model.service;

import com.campusdual.cd2026mnd1g1.api.dto.CabinDto;
import com.campusdual.cd2026mnd1g1.api.dto.CabinStayDto;
import com.campusdual.cd2026mnd1g1.api.dto.CabinUpsertDto;
import com.campusdual.cd2026mnd1g1.api.dto.PublicCabinDto;
import com.campusdual.cd2026mnd1g1.api.service.CabinService;
import com.campusdual.cd2026mnd1g1.model.entity.CabinEntity;
import com.campusdual.cd2026mnd1g1.model.entity.CabinStayEntity;
import com.campusdual.cd2026mnd1g1.model.entity.ServiceRequestEntity;
import com.campusdual.cd2026mnd1g1.model.exception.RequestConflictException;
import com.campusdual.cd2026mnd1g1.model.exception.CabinNotFoundException;
import com.campusdual.cd2026mnd1g1.model.repository.CabinRepository;
import com.campusdual.cd2026mnd1g1.model.repository.CabinStayRepository;
import com.campusdual.cd2026mnd1g1.model.repository.ServiceRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
@Transactional
public class CabinServiceImpl implements CabinService {
    private static final int TOKEN_BYTES = 32;
    private static final List<String> PENDING_STATUSES = List.of("PENDING", "ASSIGNED");

    private final CabinRepository cabinRepository;
    private final CabinStayRepository cabinStayRepository;
    private final ServiceRequestRepository requestRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public CabinServiceImpl(
            CabinRepository cabinRepository,
            CabinStayRepository cabinStayRepository,
            ServiceRequestRepository requestRepository) {
        this.cabinRepository = cabinRepository;
        this.cabinStayRepository = cabinStayRepository;
        this.requestRepository = requestRepository;
    }

    @Override
    public List<CabinDto> findCabins() {
        List<CabinEntity> cabins = cabinRepository.findAll().stream()
                .sorted((first, second) -> first.getCabinNumber().compareTo(second.getCabinNumber()))
                .toList();
        List<ServiceRequestEntity> requests = requestRepository.findAll();
        List<CabinDto> result = new ArrayList<>(cabins.size());
        for (CabinEntity cabin : cabins) {
            CabinStayEntity activeStay = cabinStayRepository
                    .findFirstByCabinCabinIdAndEndedAtIsNullOrderByStartedAtDesc(cabin.getCabinId())
                    .orElse(null);
            if (activeStay != null && (activeStay.getAccessToken() == null
                    || activeStay.getAccessToken().isBlank())) {
                activeStay.setAccessToken(generateUniqueAccessToken());
            }
            int pendingCount = 0;
            LocalDateTime latestRequestAt = null;
            for (ServiceRequestEntity request : requests) {
                if (!cabin.getCabinId().equals(request.getCabin().getCabinId())) {
                    continue;
                }
                if (latestRequestAt == null) {
                    latestRequestAt = request.getCreatedAt();
                }
                if (PENDING_STATUSES.contains(request.getStatus())) {
                    pendingCount++;
                }
            }
            result.add(new CabinDto(
                    cabin.getCabinId(),
                    cabin.getCabinNumber(),
                    pendingCount,
                    latestRequestAt,
                    activeStay == null ? null : activeStay.getAccessToken(),
                    activeStay != null,
                    cabin.getActive()));
        }
        return result;
    }

    @Override
    public CabinDto createCabin(CabinUpsertDto request) {
        int cabinNumber = validateCabinNumber(request);
        if (cabinRepository.existsByCabinNumber(cabinNumber)) {
            throw new RequestConflictException("Ya existe un camarote con ese número");
        }
        CabinEntity cabin = new CabinEntity();
        cabin.setCabinNumber(cabinNumber);
        cabin.setActive(true);
        return mapCabin(cabinRepository.saveAndFlush(cabin));
    }

    @Override
    public CabinDto updateCabin(Long cabinId, CabinUpsertDto request) {
        CabinEntity cabin = findActiveCabinForUpdate(cabinId);
        int cabinNumber = validateCabinNumber(request);
        if (cabinRepository.existsByCabinNumberAndCabinIdNot(cabinNumber, cabinId)) {
            throw new RequestConflictException("Ya existe un camarote con ese número");
        }
        cabin.setCabinNumber(cabinNumber);
        return mapCabin(cabin);
    }

    @Override
    public void deactivateCabin(Long cabinId) {
        CabinEntity cabin = findActiveCabinForUpdate(cabinId);
        cabin.setActive(false);
        LocalDateTime endedAt = LocalDateTime.now();
        cabinStayRepository.findAllByCabinCabinIdAndEndedAtIsNull(cabinId)
                .forEach(stay -> stay.setEndedAt(endedAt));
    }

    @Override
    public CabinDto activateCabin(Long cabinId) {
        validateCabinId(cabinId);
        CabinEntity cabin = cabinRepository.findByIdForUpdate(cabinId)
                .orElseThrow(() -> new CabinNotFoundException(cabinId));
        if (Boolean.TRUE.equals(cabin.getActive())) {
            return mapCabin(cabin);
        }
        cabin.setActive(true);
        return mapCabin(cabin);
    }

    @Override
    public void deleteCabin(Long cabinId) {
        validateCabinId(cabinId);
        CabinEntity cabin = cabinRepository.findByIdForUpdate(cabinId)
                .orElseThrow(() -> new CabinNotFoundException(cabinId));
        if (requestRepository.existsByCabinCabinId(cabinId)
                || cabinStayRepository.existsByCabinCabinId(cabinId)) {
            throw new RequestConflictException(
                    "No se puede eliminar definitivamente el camarote porque conserva estancias o solicitudes históricas. Desactívalo para conservar sus datos.");
        }
        cabinRepository.delete(cabin);
    }

    @Override
    public CabinStayDto startStay(Long cabinId) {
        CabinEntity cabin = findActiveCabinForUpdate(cabinId);
        LocalDateTime now = LocalDateTime.now();
        cabinStayRepository.findActiveByCabinIdForUpdate(cabinId)
                .ifPresent(activeStay -> activeStay.setEndedAt(now));

        CabinStayEntity stay = new CabinStayEntity();
        stay.setCabin(cabin);
        stay.setAccessToken(generateUniqueAccessToken());
        stay.setStartedAt(now);
        stay = cabinStayRepository.saveAndFlush(stay);
        return new CabinStayDto(stay.getStayId(), cabinId, cabin.getCabinNumber(), stay.getAccessToken(), now);
    }

    @Override
    public void endStay(Long cabinId) {
        findActiveCabinForUpdate(cabinId);
        CabinStayEntity activeStay = cabinStayRepository.findActiveByCabinIdForUpdate(cabinId)
                .orElseThrow(() -> new RequestConflictException("El camarote no tiene una estancia activa"));
        activeStay.setEndedAt(LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public PublicCabinDto findPublicCabin(String accessToken) {
        CabinStayEntity stay = findActiveStay(accessToken);
        return new PublicCabinDto(stay.getCabin().getCabinNumber());
    }

    private CabinEntity findActiveCabinForUpdate(Long cabinId) {
        validateCabinId(cabinId);
        CabinEntity cabin = cabinRepository.findByIdForUpdate(cabinId)
                .orElseThrow(() -> new CabinNotFoundException(cabinId));
        if (!Boolean.TRUE.equals(cabin.getActive())) {
            throw new RequestConflictException("El camarote está desactivado y no admite nuevas operaciones");
        }
        return cabin;
    }

    private void validateCabinId(Long cabinId) {
        if (cabinId == null || cabinId < 0) {
            throw new IllegalArgumentException("El identificador del camarote no es válido");
        }
    }

    private CabinStayEntity findActiveStay(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("El enlace del camarote no es válido");
        }
        return cabinStayRepository.findByAccessTokenAndCabinActiveTrueAndEndedAtIsNull(accessToken)
                .orElseThrow(() -> new RequestConflictException("El enlace de la estancia no está activo"));
    }

    private int validateCabinNumber(CabinUpsertDto request) {
        if (request == null || request.cabinNumber() == null || request.cabinNumber() <= 0) {
            throw new IllegalArgumentException("El número de camarote debe ser un entero positivo");
        }
        return request.cabinNumber();
    }

    private String generateUniqueAccessToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        String token;
        do {
            secureRandom.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } while (cabinStayRepository.existsByAccessToken(token));
        return token;
    }

    private CabinDto mapCabin(CabinEntity cabin) {
        return new CabinDto(
                cabin.getCabinId(),
                cabin.getCabinNumber(),
                0,
                null,
                cabinStayRepository.findFirstByCabinCabinIdAndEndedAtIsNullOrderByStartedAtDesc(cabin.getCabinId())
                        .map(CabinStayEntity::getAccessToken)
                        .orElse(null),
                cabinStayRepository.existsByCabinCabinIdAndEndedAtIsNull(cabin.getCabinId()),
                cabin.getActive());
    }
}
