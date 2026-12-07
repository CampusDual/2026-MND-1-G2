package com.campusdual.cd2026mnd1g1.api.service;

import com.campusdual.cd2026mnd1g1.api.dto.RequestCategoryDto;
import com.campusdual.cd2026mnd1g1.api.dto.RequestSubcategoryDto;
import com.campusdual.cd2026mnd1g1.api.dto.AdminRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.ServiceRequestCreateDto;
import com.campusdual.cd2026mnd1g1.api.dto.ServiceRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.WorkerRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.WorkerDto;
import com.campusdual.cd2026mnd1g1.api.dto.WorkerCreateDto;
import com.campusdual.cd2026mnd1g1.api.dto.WorkerUpdateDto;
import com.campusdual.cd2026mnd1g1.api.dto.TaskResolutionDto;
import com.campusdual.cd2026mnd1g1.api.dto.TaskAttemptDto;

import java.time.LocalDate;
import java.util.List;

public interface RequestService {

    List<RequestCategoryDto> findCategories(String type);

    List<RequestSubcategoryDto> findSubcategories(Long categoryId);

    ServiceRequestDto create(ServiceRequestCreateDto request);

    List<ServiceRequestDto> findAll();

    ServiceRequestDto findById(Long id);

    List<WorkerDto> findWorkers();

    WorkerDto createWorker(WorkerCreateDto request);

    WorkerDto updateWorker(Long workerId, WorkerUpdateDto request);

    WorkerDto deactivateWorker(Long workerId);

    WorkerDto activateWorker(Long workerId);

    void deleteWorker(Long workerId);

    WorkerDto findCurrentWorker(String username);

    List<WorkerRequestDto> findAssignedByDepartment(String department, Long workerId);

    List<WorkerRequestDto> findAssignedByDepartmentForUser(String department, String username);

    List<WorkerRequestDto> findResolvedByDepartment(String department, Long workerId);

    List<WorkerRequestDto> findResolvedByDepartmentForUser(String department, String username);

    List<AdminRequestDto> findAllForAdmin();

    /**
     * Busca las solicitudes administrativas aplicando todos los filtros opcionales.
     *
     * @param startDate fecha inicial inclusiva
     * @param endDate fecha final inclusiva
     * @param cabinNumber número de camarote
     * @param categoryId identificador de categoría
     * @param subcategoryId identificador de subcategoría
     * @return solicitudes que cumplen los filtros
     */
    List<AdminRequestDto> findAllForAdmin(
            LocalDate startDate,
            LocalDate endDate,
            Integer cabinNumber,
            Long categoryId,
            Long subcategoryId);

    /**
     * Busca las solicitudes administrativas aplicando filtros opcionales y de asignación.
     *
     * @param startDate fecha inicial inclusiva
     * @param endDate fecha final inclusiva
     * @param cabinNumber número de camarote
     * @param categoryId identificador de categoría
     * @param subcategoryId identificador de subcategoría
     * @param assigned true para asignadas, false para pendientes y null para todas
     * @return solicitudes que cumplen los filtros
     */
    List<AdminRequestDto> findAllForAdmin(
            LocalDate startDate,
            LocalDate endDate,
            Integer cabinNumber,
            Long categoryId,
            Long subcategoryId,
            Boolean assigned);

    AdminRequestDto assign(Long requestId, Long workerId);

    WorkerRequestDto start(Long requestId, String department, Long workerId);

    WorkerRequestDto startForUser(Long requestId, String department, String username);

    WorkerRequestDto resolve(Long requestId, String department, Long workerId, String username);

    WorkerRequestDto resolveForUser(Long requestId, String department, String username);

    WorkerRequestDto resolveWithDestinations(Long requestId, String department, Long workerId,
                                              String username, TaskResolutionDto resolution);

    WorkerRequestDto resolveWithDestinationsForUser(Long requestId, String department,
                                                     String username, TaskResolutionDto resolution);

    WorkerRequestDto registerAttempt(Long requestId, String department, Long workerId,
                                     String username, TaskAttemptDto attempt);

    WorkerRequestDto registerAttemptForUser(Long requestId, String department,
                                            String username, TaskAttemptDto attempt);

    AdminRequestDto setPriority(Long requestId, String priority, String username);

    ServiceRequestDto cancelOwnedRequest(Long requestId, String username);

    ServiceRequestDto createForStay(String cabinToken, ServiceRequestCreateDto request);

    List<ServiceRequestDto> findRequestsForStay(String cabinToken);

    ServiceRequestDto findStayRequest(String cabinToken, Long requestId);

    ServiceRequestDto cancelStayRequest(String cabinToken, Long requestId);
}
