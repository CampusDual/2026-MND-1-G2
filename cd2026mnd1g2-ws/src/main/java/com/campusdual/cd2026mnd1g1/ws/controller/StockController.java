package com.campusdual.cd2026mnd1g1.ws.controller;

import com.campusdual.cd2026mnd1g1.api.dto.StockCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockSummaryDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.LaundryMoveDto;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.security.Principal;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/stock")
@PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
public class StockController {
    private static final Set<String> WORKER_TASK_MOVEMENT_TYPES =
            Set.of("CONSUMPTION", "TO_LAUNDRY", "FROM_LAUNDRY", "DISPOSAL");

    private final StockService stockService;
    private final StockEventController stockEventController;
    private final RequestService requestService;

    public StockController(StockService stockService, StockEventController stockEventController,
                           RequestService requestService) {
        this.stockService = stockService;
        this.stockEventController = stockEventController;
        this.requestService = requestService;
    }

    /**
     * Abre un flujo SSE con eventos de cambios persistidos de stock.
     *
     * @return flujo de eventos de inventario
     */
    @GetMapping("/events")
    public SseEmitter stockEvents() {
        return stockEventController.subscribe();
    }

    @PostMapping("/laundry/move")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<StockProductDto> moveLaundry(
            @RequestBody LaundryMoveDto request,
            Principal principal,
            Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin && !"HOUSEKEEPING".equals(requestService.findCurrentWorker(principal.getName()).department())) {
            throw new AccessDeniedException("Solo el Servicio de habitaciones y administración pueden gestionar Lavandería");
        }
        return ResponseEntity.ok(stockService.moveLaundry(request, principal.getName()));
    }

    /**
     * Devuelve el resumen de productos de stock disponibles para solicitudes de servicio.
     *
     * @return productos y numero de productos diferentes
     */
    @GetMapping
    public ResponseEntity<StockSummaryDto> getStock() {
        return ResponseEntity.ok(stockService.findStock());
    }

    /**
     * Crea un producto y registra su stock inicial.
     *
     * @param request datos del producto
     * @param principal usuario autenticado
     * @return producto creado
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StockProductDto> createProduct(
            @RequestBody StockCreateRequestDto request,
            Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stockService.createProduct(request, principal.getName()));
    }

    /**
     * Actualiza datos descriptivos y el mínimo de un producto existente.
     *
     * @param productId identificador del producto
     * @param request datos modificables
     * @return producto actualizado
     */
    @PutMapping("/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StockProductDto> updateProduct(
            @PathVariable Long productId,
            @RequestBody StockUpdateRequestDto request) {
        return ResponseEntity.ok(stockService.updateProduct(productId, request));
    }

    /**
     * Registra un movimiento de inventario asociado opcionalmente a una tarea.
     *
     * @param productId identificador del producto
     * @param request datos del movimiento
     * @param principal usuario autenticado
     * @return movimiento persistido
     */
    @PostMapping("/{productId}/movements")
    public ResponseEntity<StockMovementDto> createMovement(
            @PathVariable Long productId,
            @RequestBody StockMovementCreateRequestDto request,
            @RequestParam(required = false) Long workerId,
            Principal principal,
            Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin && (request == null
                || request.serviceRequestId() == null
                || !WORKER_TASK_MOVEMENT_TYPES.contains(request.movementType()))) {
            throw new AccessDeniedException(
                    "Los trabajadores solo pueden registrar movimientos asociados a tareas asignadas");
        }
        Long movementWorkerId = isAdmin ? workerId : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stockService.createMovement(productId, request, principal.getName(), movementWorkerId));
    }

    /**
     * Consulta el historial de movimientos de un producto.
     *
     * @param productId identificador del producto
     * @return historial ordenado del más reciente al más antiguo
     */
    @GetMapping("/{productId}/movements")
    public ResponseEntity<List<StockMovementDto>> findMovements(@PathVariable Long productId) {
        return ResponseEntity.ok(stockService.findMovements(productId));
    }
}
