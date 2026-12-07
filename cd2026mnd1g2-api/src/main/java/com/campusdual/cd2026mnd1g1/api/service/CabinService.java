package com.campusdual.cd2026mnd1g1.api.service;

import com.campusdual.cd2026mnd1g1.api.dto.CabinDto;
import com.campusdual.cd2026mnd1g1.api.dto.CabinStayDto;
import com.campusdual.cd2026mnd1g1.api.dto.CabinUpsertDto;
import com.campusdual.cd2026mnd1g1.api.dto.PublicCabinDto;

import java.util.List;

public interface CabinService {

    List<CabinDto> findCabins();

    CabinDto createCabin(CabinUpsertDto request);

    CabinDto updateCabin(Long cabinId, CabinUpsertDto request);

    void deactivateCabin(Long cabinId);

    CabinDto activateCabin(Long cabinId);

    void deleteCabin(Long cabinId);

    CabinStayDto startStay(Long cabinId);

    void endStay(Long cabinId);

    PublicCabinDto findPublicCabin(String accessToken);
}
