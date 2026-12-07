package com.campusdual.cd2026mnd1g1.ws.controller;

import com.campusdual.cd2026mnd1g1.api.dto.*;
import com.campusdual.cd2026mnd1g1.api.service.CabinService;
import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CabinController {
    private final CabinService cabinService;
    private final RequestService requestService;

    public CabinController(CabinService cabinService, RequestService requestService) {
        this.cabinService = cabinService;
        this.requestService = requestService;
    }

    @GetMapping("/admin/cabins")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CabinDto>> findCabins() {
        return ResponseEntity.ok(cabinService.findCabins());
    }

    @PostMapping("/admin/cabins")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CabinDto> createCabin(@RequestBody CabinUpsertDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cabinService.createCabin(request));
    }

    @PutMapping("/admin/cabins/{cabinId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CabinDto> updateCabin(
            @PathVariable Long cabinId, @RequestBody CabinUpsertDto request) {
        return ResponseEntity.ok(cabinService.updateCabin(cabinId, request));
    }

    /** Elimina el camarote únicamente si no tiene historial asociado. */
    @DeleteMapping("/admin/cabins/{cabinId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteCabin(@PathVariable Long cabinId) {
        cabinService.deleteCabin(cabinId);
        return ResponseEntity.noContent().build();
    }

    /** Desactiva el camarote conservando estancias y solicitudes históricas. */
    @PostMapping("/admin/cabins/{cabinId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivateCabin(@PathVariable Long cabinId) {
        cabinService.deactivateCabin(cabinId);
        return ResponseEntity.noContent().build();
    }

    /** Reactiva un camarote previamente desactivado. */
    @PostMapping("/admin/cabins/{cabinId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CabinDto> activateCabin(@PathVariable Long cabinId) {
        return ResponseEntity.ok(cabinService.activateCabin(cabinId));
    }

    @PostMapping("/admin/cabins/{cabinId}/stays")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CabinStayDto> startStay(@PathVariable Long cabinId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cabinService.startStay(cabinId));
    }

    @PostMapping("/admin/cabins/{cabinId}/stays/end")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> endStay(@PathVariable Long cabinId) {
        cabinService.endStay(cabinId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/public/cabins/{token}")
    public ResponseEntity<PublicCabinDto> findPublicCabin(@PathVariable String token) {
        return ResponseEntity.ok(cabinService.findPublicCabin(token));
    }

    @GetMapping("/public/cabins/{token}/categories")
    public ResponseEntity<List<RequestCategoryDto>> findPublicCategories(
            @PathVariable String token, @RequestParam String type) {
        cabinService.findPublicCabin(token);
        return ResponseEntity.ok(requestService.findCategories(type));
    }

    @PostMapping("/public/cabins/{token}/requests")
    public ResponseEntity<ServiceRequestDto> createPublicRequest(
            @PathVariable String token,
            @RequestBody ServiceRequestCreateDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestService.createForStay(token, request));
    }

    @GetMapping("/public/cabins/{token}/requests")
    public ResponseEntity<List<ServiceRequestDto>> findPublicRequests(
            @PathVariable String token) {
        return ResponseEntity.ok(requestService.findRequestsForStay(token));
    }

    @GetMapping("/public/cabins/{token}/requests/{requestId}")
    public ResponseEntity<ServiceRequestDto> findPublicRequest(
            @PathVariable String token,
            @PathVariable Long requestId) {
        return ResponseEntity.ok(requestService.findStayRequest(token, requestId));
    }

    @PostMapping("/public/cabins/{token}/requests/{requestId}/cancel")
    public ResponseEntity<ServiceRequestDto> cancelPublicRequest(
            @PathVariable String token,
            @PathVariable Long requestId) {
        return ResponseEntity.ok(requestService.cancelStayRequest(token, requestId));
    }
}
