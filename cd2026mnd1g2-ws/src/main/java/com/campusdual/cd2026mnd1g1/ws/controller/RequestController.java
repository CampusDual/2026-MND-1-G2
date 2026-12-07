package com.campusdual.cd2026mnd1g1.ws.controller;

import com.campusdual.cd2026mnd1g1.api.dto.*;
import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class RequestController {
    private final RequestService requestService;
    public RequestController(RequestService requestService) { this.requestService = requestService; }
    @GetMapping("/categories")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<List<RequestCategoryDto>> categories(@RequestParam String type) {
        return ResponseEntity.ok(requestService.findCategories(type));
    }
    @GetMapping("/categories/{categoryId}/subcategories")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<List<RequestSubcategoryDto>> subcategories(@PathVariable Long categoryId) {
        return ResponseEntity.ok(requestService.findSubcategories(categoryId));
    }
    @PostMapping("/requests")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceRequestDto> create(@RequestBody ServiceRequestCreateDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.create(request));
    }
    @PostMapping("/incidents")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<ServiceRequestDto> reportIncident(@RequestBody ServiceRequestCreateDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.create(request));
    }
    @GetMapping("/requests")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ServiceRequestDto>> findAll() {
        return ResponseEntity.ok(requestService.findAll());
    }
    @GetMapping("/requests/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<ServiceRequestDto> findById(@PathVariable Long id) {
        return ResponseEntity.ok(requestService.findById(id));
    }

    @PostMapping("/requests/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceRequestDto> cancel(
            @PathVariable Long id,
            Principal principal) {
        return ResponseEntity.ok(requestService.cancelOwnedRequest(id, principal.getName()));
    }

    /** Devuelve la lista de trabajadores disponibles para la pantalla de tareas. */
    @GetMapping("/workers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<WorkerDto>> findWorkers() {
        return ResponseEntity.ok(requestService.findWorkers());
    }

    @PostMapping("/workers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WorkerDto> createWorker(@RequestBody WorkerCreateDto worker) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.createWorker(worker));
    }

    @PutMapping("/workers/{workerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WorkerDto> updateWorker(
            @PathVariable Long workerId,
            @RequestBody WorkerUpdateDto worker) {
        return ResponseEntity.ok(requestService.updateWorker(workerId, worker));
    }

    /** Desactiva el acceso de un trabajador sin borrar su historial. */
    @PostMapping("/workers/{workerId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WorkerDto> deactivateWorker(@PathVariable Long workerId) {
        return ResponseEntity.ok(requestService.deactivateWorker(workerId));
    }

    /** Reactiva el acceso de un trabajador desactivado. */
    @PostMapping("/workers/{workerId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WorkerDto> activateWorker(@PathVariable Long workerId) {
        return ResponseEntity.ok(requestService.activateWorker(workerId));
    }

    /** Elimina un trabajador y su usuario cuando no hay historial asociado. */
    @DeleteMapping("/workers/{workerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteWorker(@PathVariable Long workerId) {
        requestService.deleteWorker(workerId);
        return ResponseEntity.noContent().build();
    }

    /** Devuelve exclusivamente el perfil de trabajador asociado a la sesión autenticada. */
    @GetMapping("/workers/me")
    @PreAuthorize("hasRole('WORKER')")
    public ResponseEntity<WorkerDto> findCurrentWorker(Principal principal) {
        return ResponseEntity.ok(requestService.findCurrentWorker(principal.getName()));
    }

    /**
     * Devuelve las solicitudes del administrador aplicando los filtros opcionales indicados.
     *
     * @param startDate fecha inicial inclusiva
     * @param endDate fecha final inclusiva
     * @param cabinNumber número de camarote
     * @param categoryId identificador de categoría
     * @param subcategoryId identificador de subcategoría
     * @param assigned true para tareas asignadas, false para pendientes y null para todas
     * @return solicitudes que cumplen todos los filtros recibidos
     */
    @GetMapping("/admin/requests")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AdminRequestDto>> findAdminRequests(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer cabinNumber,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long subcategoryId,
            @RequestParam(required = false) Boolean assigned) {
        return ResponseEntity.ok(requestService.findAllForAdmin(
                startDate, endDate, cabinNumber, categoryId, subcategoryId, assigned));
    }

    /** Asigna o reasigna una solicitud existente a un trabajador. */
    @PutMapping("/admin/requests/{id}/assignment")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminRequestDto> assign(
            @PathVariable Long id,
            @RequestBody WorkerAssignmentDto assignment) {
        if (assignment == null) {
            throw new IllegalArgumentException("Debes seleccionar un trabajador");
        }
        return ResponseEntity.ok(requestService.assign(id, assignment.workerId()));
    }

    /**
     * Recupera las solicitudes asignadas o en curso del trabajador seleccionado.
     *
     * @param department departamento seleccionado
     * @param workerId trabajador seleccionado
     * @return solicitudes asignadas
     */
    @GetMapping("/worker-requests/assigned")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<List<WorkerRequestDto>> findAssigned(
            @RequestParam String department,
            @RequestParam(required = false) Long workerId,
            Authentication authentication) {
        if (isAdmin(authentication)) {
            return ResponseEntity.ok(requestService.findAssignedByDepartment(department, requireWorkerId(workerId)));
        }
        return ResponseEntity.ok(requestService.findAssignedByDepartmentForUser(
                department, authentication.getName()));
    }

    /**
     * Recupera las solicitudes finalizadas del trabajador seleccionado.
     *
     * @param department departamento seleccionado
     * @param workerId trabajador seleccionado
     * @return solicitudes finalizadas
     */
    @GetMapping("/worker-requests/resolved")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<List<WorkerRequestDto>> findResolved(
            @RequestParam String department,
            @RequestParam(required = false) Long workerId,
            Authentication authentication) {
        if (isAdmin(authentication)) {
            return ResponseEntity.ok(requestService.findResolvedByDepartment(department, requireWorkerId(workerId)));
        }
        return ResponseEntity.ok(requestService.findResolvedByDepartmentForUser(
                department, authentication.getName()));
    }

    /**
     * Cambia una solicitud asignada a estado en curso.
     *
     * @param id identificador de la solicitud
     * @param department departamento seleccionado
     * @param workerId trabajador seleccionado
     * @return solicitud iniciada
     */
    @PostMapping("/worker-requests/{id}/start")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<WorkerRequestDto> start(
            @PathVariable Long id,
            @RequestParam String department,
            @RequestParam(required = false) Long workerId,
            Authentication authentication) {
        if (isAdmin(authentication)) {
            return ResponseEntity.ok(requestService.start(id, department, requireWorkerId(workerId)));
        }
        return ResponseEntity.ok(requestService.startForUser(id, department, authentication.getName()));
    }

    /**
     * Cambia una solicitud en curso a estado finalizado.
     *
     * @param id identificador de la solicitud
     * @param department departamento seleccionado
     * @param workerId trabajador seleccionado
     * @param authentication usuario autenticado
     * @return solicitud finalizada
     */
    @PostMapping("/worker-requests/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<WorkerRequestDto> resolve(
            @PathVariable Long id,
            @RequestParam String department,
            @RequestParam(required = false) Long workerId,
            Authentication authentication,
            @RequestBody(required = false) TaskResolutionDto resolution) {
        if (isAdmin(authentication)) {
            Long selectedWorkerId = requireWorkerId(workerId);
            return ResponseEntity.ok(requestService.resolveWithDestinations(
                    id, department, selectedWorkerId, authentication.getName(), resolution));
        }
        return ResponseEntity.ok(requestService.resolveWithDestinationsForUser(
                id, department, authentication.getName(), resolution));
    }

    @PostMapping("/worker-requests/{id}/attempt")
    @PreAuthorize("hasAnyRole('ADMIN', 'WORKER')")
    public ResponseEntity<WorkerRequestDto> registerAttempt(
            @PathVariable Long id,
            @RequestParam String department,
            @RequestParam(required = false) Long workerId,
            @RequestBody TaskAttemptDto attempt,
            Authentication authentication) {
        if (isAdmin(authentication)) {
            return ResponseEntity.ok(requestService.registerAttempt(
                    id, department, requireWorkerId(workerId), authentication.getName(), attempt));
        }
        return ResponseEntity.ok(requestService.registerAttemptForUser(
                id, department, authentication.getName(), attempt));
    }

    @PutMapping("/admin/requests/{id}/priority")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminRequestDto> setPriority(
            @PathVariable Long id,
            @RequestParam String priority,
            Principal principal) {
        return ResponseEntity.ok(requestService.setPriority(id, priority, principal.getName()));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private Long requireWorkerId(Long workerId) {
        if (workerId == null || workerId <= 0) {
            throw new IllegalArgumentException("Selecciona un trabajador válido");
        }
        return workerId;
    }
}
