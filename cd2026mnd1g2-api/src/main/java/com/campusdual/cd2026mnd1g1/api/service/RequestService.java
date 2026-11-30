package com.campusdual.cd2026mnd1g1.api.service;

import com.campusdual.cd2026mnd1g1.api.dto.RequestCategoryDto;
import com.campusdual.cd2026mnd1g1.api.dto.RequestSubcategoryDto;
import com.campusdual.cd2026mnd1g1.api.dto.AdminRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.ServiceRequestCreateDto;
import com.campusdual.cd2026mnd1g1.api.dto.ServiceRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.WorkerRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.WorkerDto;

import java.util.List;

public interface RequestService {

    List<RequestCategoryDto> findCategories(String type);

    List<RequestSubcategoryDto> findSubcategories(Long categoryId);

    ServiceRequestDto create(ServiceRequestCreateDto request);

    List<ServiceRequestDto> findAll();

    ServiceRequestDto findById(Long id);

    List<WorkerDto> findWorkers();

    WorkerDto findCurrentWorker(String username);

    List<WorkerRequestDto> findAssignedByDepartment(String department, Long workerId);

    List<WorkerRequestDto> findAssignedByDepartmentForUser(String department, String username);

    List<WorkerRequestDto> findResolvedByDepartment(String department, Long workerId);

    List<WorkerRequestDto> findResolvedByDepartmentForUser(String department, String username);

    List<AdminRequestDto> findAllForAdmin();

    AdminRequestDto assign(Long requestId, Long workerId);

    WorkerRequestDto start(Long requestId, String department, Long workerId);

    WorkerRequestDto startForUser(Long requestId, String department, String username);

    WorkerRequestDto resolve(Long requestId, String department, Long workerId, String username);

    WorkerRequestDto resolveForUser(Long requestId, String department, String username);
}
