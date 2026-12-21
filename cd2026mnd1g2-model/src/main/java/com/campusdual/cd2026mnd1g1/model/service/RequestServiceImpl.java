package com.campusdual.cd2026mnd1g1.model.service;

import com.campusdual.cd2026mnd1g1.api.dto.*;
import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import com.campusdual.cd2026mnd1g1.model.entity.*;
import com.campusdual.cd2026mnd1g1.model.exception.ServiceRequestNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.WorkerNotFoundException;
import com.campusdual.cd2026mnd1g1.model.exception.RequestConflictException;
import com.campusdual.cd2026mnd1g1.model.repository.*;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import java.util.LinkedHashSet;

@Service
@Transactional
public class RequestServiceImpl implements RequestService {
    private static final String PENDING = "PENDING";
    private static final String ASSIGNED = "ASSIGNED";
    private final CabinRepository cabinRepository;
    private final CabinStayRepository cabinStayRepository;
    private final RequestCategoryRepository categoryRepository;
    private final RequestSubcategoryRepository subcategoryRepository;
    private final ServiceRequestRepository requestRepository;
    private final WorkerRepository workerRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockService stockService;
    private final StockRepository stockRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public RequestServiceImpl(CabinRepository cabinRepository, CabinStayRepository cabinStayRepository,
                              RequestCategoryRepository categoryRepository,
                              RequestSubcategoryRepository subcategoryRepository, ServiceRequestRepository requestRepository,
                              WorkerRepository workerRepository, StockMovementRepository stockMovementRepository,
                              StockService stockService, StockRepository stockRepository,
                              UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder) {
        this.cabinRepository = cabinRepository;
        this.cabinStayRepository = cabinStayRepository;
        this.categoryRepository = categoryRepository;
        this.subcategoryRepository = subcategoryRepository;
        this.requestRepository = requestRepository;
        this.workerRepository = workerRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.stockService = stockService;
        this.stockRepository = stockRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RequestCategoryDto> findCategories(String type) {
        if (!"INCIDENT".equals(type) && !"SERVICE".equals(type)) throw new IllegalArgumentException("El tipo debe ser INCIDENT o SERVICE");
        return categoryRepository.findByActiveTrueAndTypeOrderByCategoryId(type).stream().map(this::mapCategory).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RequestSubcategoryDto> findSubcategories(Long categoryId) {
        if (categoryId == null || categoryId <= 0) throw new IllegalArgumentException("La categoria no es valida");
        return subcategoryRepository.findByCategoryCategoryIdAndActiveTrueOrderBySubcategoryId(categoryId)
                .stream().map(this::mapSubcategory).toList();
    }

    @Override
    public ServiceRequestDto create(ServiceRequestCreateDto request) {
        validateRequest(request);
        if (request.cabinNumber() == null || request.cabinNumber() <= 0) {
            throw new IllegalArgumentException("El número de camarote es obligatorio");
        }
        CabinEntity cabin = cabinRepository.findByCabinNumber(request.cabinNumber())
                .filter(item -> Boolean.TRUE.equals(item.getActive()))
                .orElseThrow(() -> new IllegalArgumentException("El camarote no existe o está desactivado"));
        return createRequest(request, cabin, null);
    }

    @Override
    public ServiceRequestDto createForStay(String cabinToken, ServiceRequestCreateDto request) {
        validateRequest(request);
        CabinStayEntity stay = findActiveStay(cabinToken);
        return createRequest(request, stay.getCabin(), stay);
    }

    private ServiceRequestDto createRequest(
            ServiceRequestCreateDto request, CabinEntity cabin, CabinStayEntity stay) {
        RequestCategoryEntity category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new IllegalArgumentException("La categoría no existe"));
        RequestSubcategoryEntity subcategory = subcategoryRepository.findById(request.subcategoryId())
                .orElseThrow(() -> new IllegalArgumentException("La subcategoría no existe"));
        if (!Boolean.TRUE.equals(category.getActive()) || !Boolean.TRUE.equals(subcategory.getActive())) {
            throw new RequestConflictException("La categoría o subcategoría ya no está disponible");
        }
        if (!Objects.equals(subcategory.getCategory().getCategoryId(), category.getCategoryId())) {
            throw new IllegalArgumentException("La subcategoría no pertenece a la categoría");
        }
        LocalDateTime now = LocalDateTime.now();
        ServiceRequestEntity entity = new ServiceRequestEntity();
        entity.setCabin(cabin); entity.setCategory(category); entity.setSubcategory(subcategory);
        entity.setCabinStay(stay);
        entity.setQuantity(request.quantity()); entity.setPreferredDelivery(request.preferredDelivery());
        entity.setDescription(normalizeDescription(request.description()));
        String automaticPriority = calculatePriority(category, subcategory);
        entity.setAutomaticPriority(automaticPriority);
        entity.setPriority(automaticPriority);
        entity.setPriorityManuallyChanged(false);
        entity.setAttemptCount(0);
        entity.setStatus(PENDING); entity.setCreatedAt(now); entity.setUpdatedAt(now);
        RequestStatusHistoryEntity history = new RequestStatusHistoryEntity();
        history.setServiceRequest(entity); history.setNewStatus(PENDING); history.setChangedAt(now);
        entity.getStatusHistory().add(history);
        return mapRequest(requestRepository.save(entity));
    }

    @Override
    public List<ServiceRequestDto> findAll() {
        return requestRepository.findAll().stream()
                .sorted(Comparator.comparing(ServiceRequestEntity::getCreatedAt).reversed())
                .map(this::mapRequest).toList();
    }

    @Override
    public ServiceRequestDto findById(Long id) {
        if (id == null || id < 0) throw new IllegalArgumentException("El id no es valido");
        ServiceRequestEntity request = requestRepository.findById(id)
                .orElseThrow(() -> new ServiceRequestNotFoundException(id));
        return mapRequest(request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkerDto> findWorkers() {
        return workerRepository.findAll().stream()
                .filter(worker -> worker.getUser().getRoles().stream()
                        .anyMatch(role -> "ROLE_WORKER".equals(role.getName())))
                .sorted(Comparator.comparing(worker -> worker.getUser().getUsername()))
                .map(worker -> new WorkerDto(worker.getWorkerId(), worker.getUser().getUsername(),
                        normalizeDepartment(worker.getDepartment()), worker.getUser().getEnabled()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public WorkerDto findCurrentWorker(String username) {
        WorkerEntity worker = findWorkerByUsername(username);
        return new WorkerDto(worker.getWorkerId(), worker.getUser().getUsername(),
                normalizeDepartment(worker.getDepartment()), worker.getUser().getEnabled());
    }

    @Override
    public WorkerDto createWorker(WorkerCreateDto request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("El nombre del trabajador es obligatorio");
        }
        String department = normalizeDepartment(request.department());
        String username = request.name().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", ".");
        if (userRepository.existsByUsername(username)) {
            throw new RequestConflictException("Ya existe un usuario con ese nombre");
        }
        String password = request.password() == null || request.password().isBlank()
                ? "worker1234" : request.password();
        if (password.length() < 8) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 8 caracteres");
        }
        RoleEntity workerRole = roleRepository.findByName("ROLE_WORKER")
                .orElseGet(() -> {
                    RoleEntity role = new RoleEntity();
                    role.setName("ROLE_WORKER");
                    return roleRepository.save(role);
                });
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setEnabled(true);
        user.setRoles(new LinkedHashSet<>(List.of(workerRole)));
        user = userRepository.save(user);
        WorkerEntity worker = new WorkerEntity();
        worker.setUser(user);
        worker.setDepartment(department);
        worker = workerRepository.save(worker);
        return new WorkerDto(worker.getWorkerId(), user.getUsername(), department, user.getEnabled());
    }

    @Override
    public WorkerDto updateWorker(Long workerId, WorkerUpdateDto request) {
        WorkerEntity worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId == null ? "" : workerId.toString()));
        if (request == null) {
            throw new IllegalArgumentException("Los datos del trabajador son obligatorios");
        }
        if (request.name() != null && !request.name().isBlank()) {
            String username = request.name().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", ".");
            if (!username.equals(worker.getUser().getUsername())
                    && userRepository.existsByUsername(username)) {
                throw new RequestConflictException("Ya existe un usuario con ese nombre");
            }
            worker.getUser().setUsername(username);
        }
        if (request.password() != null && !request.password().isBlank()) {
            if (request.password().length() < 8) {
                throw new IllegalArgumentException("La contraseña debe tener al menos 8 caracteres");
            }
            worker.getUser().setPassword(passwordEncoder.encode(request.password()));
        }
        if (request.department() != null) {
            worker.setDepartment(normalizeDepartment(request.department()));
        }
        if (request.active() != null) {
            worker.getUser().setEnabled(request.active());
        }
        workerRepository.save(worker);
        userRepository.save(worker.getUser());
        return new WorkerDto(worker.getWorkerId(), worker.getUser().getUsername(),
                normalizeDepartment(worker.getDepartment()), worker.getUser().getEnabled());
    }

    @Override
    public WorkerDto deactivateWorker(Long workerId) {
        WorkerEntity worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId == null ? "" : workerId.toString()));
        worker.getUser().setEnabled(false);
        userRepository.save(worker.getUser());
        return new WorkerDto(worker.getWorkerId(), worker.getUser().getUsername(),
                normalizeDepartment(worker.getDepartment()), false);
    }

    @Override
    public WorkerDto activateWorker(Long workerId) {
        WorkerEntity worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId == null ? "" : workerId.toString()));
        worker.getUser().setEnabled(true);
        userRepository.save(worker.getUser());
        return new WorkerDto(worker.getWorkerId(), worker.getUser().getUsername(),
                normalizeDepartment(worker.getDepartment()), true);
    }

    @Override
    public void deleteWorker(Long workerId) {
        WorkerEntity worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId == null ? "" : workerId.toString()));
        if (requestRepository.existsByWorkerWorkerId(workerId)
                || stockMovementRepository.existsByWorkerWorkerId(workerId)) {
            throw new RequestConflictException(
                    "No se puede eliminar definitivamente al trabajador porque tiene tareas o movimientos históricos. Desactívalo para conservar su historial.");
        }
        UserEntity user = worker.getUser();
        workerRepository.delete(worker);
        userRepository.delete(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkerRequestDto> findAssignedByDepartment(String department, Long workerId) {
        validateDepartment(department);
        WorkerEntity worker = findWorker(workerId);
        return requestRepository.findAssignedByDepartmentAndWorker(department, worker.getWorkerId()).stream()
                .map(this::mapWorkerRequest).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkerRequestDto> findAssignedByDepartmentForUser(String department, String username) {
        return findAssignedByDepartment(department, findWorkerByUsername(username).getWorkerId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkerRequestDto> findResolvedByDepartment(String department, Long workerId) {
        validateDepartment(department);
        WorkerEntity worker = findWorker(workerId);
        return requestRepository.findResolvedByDepartmentAndWorker(department, worker.getWorkerId()).stream()
                .map(this::mapWorkerRequest).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkerRequestDto> findResolvedByDepartmentForUser(String department, String username) {
        return findResolvedByDepartment(department, findWorkerByUsername(username).getWorkerId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminRequestDto> findAllForAdmin() {
        return findAllForAdmin(null, null, null, null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminRequestDto> findAllForAdmin(
            LocalDate startDate,
            LocalDate endDate,
            Integer cabinNumber,
            Long categoryId,
            Long subcategoryId) {
        return findAllForAdmin(startDate, endDate, cabinNumber, categoryId, subcategoryId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminRequestDto> findAllForAdmin(
            LocalDate startDate,
            LocalDate endDate,
            Integer cabinNumber,
            Long categoryId,
            Long subcategoryId,
            Boolean assigned) {
        validateAdminRequestFilters(startDate, endDate, cabinNumber, categoryId, subcategoryId);
        LocalDateTime startDateTime = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate == null ? null : endDate.atTime(LocalTime.MAX);
        return requestRepository.findAllForAdmin(
                        startDateTime, endDateTime, cabinNumber, categoryId, subcategoryId, assigned)
                .stream()
                .map(this::mapAdminRequest)
                .toList();
    }

    @Override
    public AdminRequestDto assign(Long requestId, Long workerId) {
        if (requestId == null || requestId < 0) {
            throw new IllegalArgumentException("El identificador de la solicitud no es válido");
        }
        WorkerEntity worker = findWorker(workerId);
        if (!Boolean.TRUE.equals(worker.getUser().getEnabled())) {
            throw new RequestConflictException("No se pueden asignar tareas a un trabajador desactivado");
        }
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        String requestDepartment = getDepartment(request);
        if (!Objects.equals(normalizeDepartment(worker.getDepartment()), requestDepartment)) {
            throw new RequestConflictException(
                    "El trabajador no pertenece al departamento de la solicitud");
        }
        if ("RESOLVED".equals(request.getStatus())) {
            throw new RequestConflictException("No se puede reasignar una solicitud finalizada");
        }
        boolean alreadyAssignedToWorker = request.getWorker() != null
                && Objects.equals(request.getWorker().getWorkerId(), worker.getWorkerId());
        if (alreadyAssignedToWorker) {
            if (PENDING.equals(request.getStatus())) {
                transition(request, ASSIGNED);
                return mapAdminRequest(requestRepository.save(request));
            }
            return mapAdminRequest(request);
        }
        request.setWorker(worker);
        if (PENDING.equals(request.getStatus())) {
            transition(request, ASSIGNED);
        }
        return mapAdminRequest(requestRepository.save(request));
    }

    @Override
    public WorkerRequestDto start(Long requestId, String department, Long workerId) {
        validateDepartment(department);
        WorkerEntity worker = findWorker(workerId);
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        validateDepartmentOfRequest(request, department);
        validateWorker(request, worker);
        if (!"ASSIGNED".equals(request.getStatus())) {
            throw new RequestConflictException("La solicitud debe estar asignada antes de iniciarse");
        }
        transition(request, "IN_PROGRESS");
        return mapWorkerRequest(requestRepository.save(request));
    }

    @Override
    public WorkerRequestDto startForUser(Long requestId, String department, String username) {
        return start(requestId, department, findWorkerByUsername(username).getWorkerId());
    }

    @Override
    public WorkerRequestDto resolve(Long requestId, String department, Long workerId, String username) {
        ServiceRequestEntity request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        Integer deliveredQuantity = request.getQuantity();
        List<TaskProductDestinationDto> destinations = stockRepository
                .findAllBySubcategorySubcategoryId(request.getSubcategory().getSubcategoryId()).stream()
                .map(product -> new TaskProductDestinationDto(
                        product.getProductId(), deliveredQuantity, 0, 0, 0))
                .toList();
        return resolveWithDestinations(
                requestId, department, workerId, username,
                new TaskResolutionDto(
                        deliveredQuantity,
                        0,
                        destinations,
                        "resolve-" + requestId + "-" + System.nanoTime()));
    }

    @Override
    public WorkerRequestDto resolveForUser(Long requestId, String department, String username) {
        WorkerEntity worker = findWorkerByUsername(username);
        return resolve(requestId, department, worker.getWorkerId(), username);
    }

    @Override
    public WorkerRequestDto resolveWithDestinations(Long requestId, String department, Long workerId,
                                                     String username, TaskResolutionDto resolution) {
        validateDepartment(department);
        WorkerEntity worker = findWorker(workerId);
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        validateDepartmentOfRequest(request, department);
        validateWorker(request, worker);
        if (!"IN_PROGRESS".equals(request.getStatus())) {
            throw new RequestConflictException("La solicitud debe estar en curso antes de finalizarse");
        }
        int requested = request.getQuantity() == null ? 0 : request.getQuantity();
        Integer delivered = resolution == null ? null : resolution.deliveredQuantity();
        if (delivered != null) {
            if (delivered < 0) {
                throw new IllegalArgumentException("La cantidad realizada no puede ser negativa");
            }
            request.setDeliveredQuantity(delivered);
        }
        List<StockEntity> associated = stockRepository
                .findAllBySubcategorySubcategoryId(request.getSubcategory().getSubcategoryId());
        if (!associated.isEmpty()) {
            if (resolution == null || resolution.products() == null || resolution.products().isEmpty()) {
                throw new IllegalArgumentException("Debes indicar el destino de todos los productos");
            }
            if (resolution.idempotencyKey() == null || resolution.idempotencyKey().isBlank()) {
                throw new IllegalArgumentException("Falta la clave de idempotencia de la resolución");
            }
            for (StockEntity product : associated) {
                TaskProductDestinationDto destination = resolution.products().stream()
                        .filter(item -> item != null && Objects.equals(item.productId(), product.getProductId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Falta la distribución del producto " + product.getName()));
                int laundryQuantity = destination.laundryQuantity() == null ? 0 : destination.laundryQuantity();
                int disposalQuantity = destination.disposalQuantity() == null ? 0 : destination.disposalQuantity();
                int deliveredQuantity = destination.deliveredQuantity() == null
                        ? (delivered == null ? 0 : delivered) : destination.deliveredQuantity();
                int collectedQuantity = destination.collectedQuantity() == null
                        ? (laundryQuantity + disposalQuantity) : destination.collectedQuantity();

                if (laundryQuantity < 0 || disposalQuantity < 0
                        || deliveredQuantity < 0 || collectedQuantity < 0) {
                    throw new IllegalArgumentException("Las cantidades de material no pueden ser negativas");
                }
                if ("REUSABLE".equals(product.getStockType())) {
                    if (collectedQuantity != laundryQuantity + disposalQuantity) {
                        throw new IllegalArgumentException(
                                "La cantidad recogida debe coincidir con lavandería más desecho");
                    }
                    if (deliveredQuantity > 0) {
                        stockService.createMovement(product.getProductId(), new StockMovementCreateRequestDto(
                                "DELIVERY_TO_CABIN", deliveredQuantity, "WAREHOUSE", "Entrega al camarote",
                                resolution.idempotencyKey() + "-delivery-" + product.getProductId(),
                                request.getServiceRequestId()), username, worker.getWorkerId());
                    }
                    if (laundryQuantity > 0) {
                        stockService.createMovement(product.getProductId(), new StockMovementCreateRequestDto(
                                "COLLECTION_TO_LAUNDRY", laundryQuantity, null, "Recogida para lavandería",
                                resolution.idempotencyKey() + "-collected-laundry-" + product.getProductId(),
                                request.getServiceRequestId()), username, worker.getWorkerId());
                    }
                    if (disposalQuantity > 0) {
                        stockService.createMovement(product.getProductId(), new StockMovementCreateRequestDto(
                                "COLLECTION_TO_DISPOSAL", disposalQuantity, null, "Recogida y baja",
                                resolution.idempotencyKey() + "-collected-disposal-" + product.getProductId(),
                                request.getServiceRequestId()), username, worker.getWorkerId());
                    }
                } else {
                    if (collectedQuantity > 0 || laundryQuantity > 0 || disposalQuantity > 0) {
                        throw new IllegalArgumentException(
                                "Los productos consumibles no admiten recogida, lavandería ni desecho");
                    }
                    long alreadyConsumed = stockMovementRepository
                            .findAllByServiceRequestServiceRequestId(request.getServiceRequestId()).stream()
                            .filter(movement -> Objects.equals(
                                    movement.getProduct().getProductId(), product.getProductId()))
                            .filter(movement -> "CONSUMPTION".equals(movement.getMovementType()))
                            .mapToLong(StockMovementEntity::getQuantity)
                            .sum();
                    if (alreadyConsumed > deliveredQuantity) {
                        throw new RequestConflictException(
                                "El consumo registrado supera la cantidad realmente entregada");
                    }
                    int consumptionQuantity = deliveredQuantity - Math.toIntExact(alreadyConsumed);
                    if (consumptionQuantity > 0) {
                        stockService.createMovement(product.getProductId(), new StockMovementCreateRequestDto(
                                "CONSUMPTION", consumptionQuantity, null, null,
                                resolution.idempotencyKey() + "-consumption-" + product.getProductId(),
                                request.getServiceRequestId()), username, worker.getWorkerId());
                    }
                }
            }
        }
        if (requested > 0 && delivered != null && delivered < requested) {
            transition(request, "PARTIAL");
        } else {
            transition(request, "RESOLVED");
        }
        return mapWorkerRequest(requestRepository.save(request));
    }

    @Override
    public WorkerRequestDto resolveWithDestinationsForUser(Long requestId, String department,
                                                            String username, TaskResolutionDto resolution) {
        WorkerEntity worker = findWorkerByUsername(username);
        return resolveWithDestinations(requestId, department, worker.getWorkerId(), username, resolution);
    }

    @Override
    public WorkerRequestDto registerAttempt(Long requestId, String department, Long workerId,
                                            String username, TaskAttemptDto attempt) {
        validateDepartment(department);
        WorkerEntity worker = findWorker(workerId);
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        validateDepartmentOfRequest(request, department);
        validateWorker(request, worker);
        if (attempt == null || attempt.reason() == null || attempt.reason().isBlank()) {
            throw new IllegalArgumentException("Indica el motivo por el que no se pudo completar");
        }
        request.setAttemptCount(request.getAttemptCount() + 1);
        request.setCannotCompleteReason(attempt.reason().trim());
        request.setCannotCompleteComment(attempt.comment());
        transition(request, Boolean.TRUE.equals(attempt.resolved()) ? "RESOLVED" : "CANNOT_COMPLETE");
        return mapWorkerRequest(requestRepository.save(request));
    }

    @Override
    public WorkerRequestDto registerAttemptForUser(Long requestId, String department,
                                                   String username, TaskAttemptDto attempt) {
        WorkerEntity worker = findWorkerByUsername(username);
        return registerAttempt(requestId, department, worker.getWorkerId(), username, attempt);
    }

    @Override
    public AdminRequestDto setPriority(Long requestId, String priority, String username) {
        if (!List.of("URGENTE", "ALTA", "NORMAL", "BAJA").contains(priority)) {
            throw new IllegalArgumentException("Prioridad no válida");
        }
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        request.setPriority(priority);
        request.setPriorityManuallyChanged(true);
        return mapAdminRequest(requestRepository.save(request));
    }

    @Override
    public ServiceRequestDto cancelOwnedRequest(Long requestId, String username) {
        if (requestId == null || requestId <= 0) {
            throw new IllegalArgumentException("La solicitud no es válida");
        }
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        if (!List.of(PENDING, ASSIGNED).contains(request.getStatus())) {
            throw new RequestConflictException(
                    "Solo se puede cancelar una solicitud pendiente o asignada");
        }
        transition(request, "CANCELLED");
        request.setCancelledAt(LocalDateTime.now());
        request.setCancelledBy(username);
        request = requestRepository.save(request);
        return mapRequest(request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequestDto> findRequestsForStay(String cabinToken) {
        CabinStayEntity stay = findActiveStay(cabinToken);
        return requestRepository.findAllByCabinStayStayIdOrderByCreatedAtDesc(stay.getStayId())
                .stream().map(this::mapRequest).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceRequestDto findStayRequest(String cabinToken, Long requestId) {
        CabinStayEntity stay = findActiveStay(cabinToken);
        ServiceRequestEntity request = requestRepository.findById(requestId)
                .filter(item -> item.getCabinStay() != null
                        && stay.getStayId().equals(item.getCabinStay().getStayId()))
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        return mapRequest(request);
    }

    @Override
    public ServiceRequestDto cancelStayRequest(String cabinToken, Long requestId) {
        CabinStayEntity stay = findActiveStay(cabinToken);
        if (requestId == null || requestId <= 0) {
            throw new IllegalArgumentException("La solicitud no es válida");
        }
        ServiceRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ServiceRequestNotFoundException(requestId));
        if (request.getCabinStay() == null || !stay.getStayId().equals(request.getCabinStay().getStayId())) {
            throw new ServiceRequestNotFoundException(requestId);
        }
        if (!List.of(PENDING, ASSIGNED).contains(request.getStatus())) {
            throw new RequestConflictException("Solo se puede cancelar una solicitud pendiente o asignada");
        }
        transition(request, "CANCELLED");
        request.setCancelledAt(LocalDateTime.now());
        request.setCancelledBy("CLIENT");
        return mapRequest(requestRepository.save(request));
    }

    private CabinStayEntity findActiveStay(String cabinToken) {
        if (cabinToken == null || cabinToken.isBlank()) {
            throw new RequestConflictException("El enlace del camarote es obligatorio");
        }
        return cabinStayRepository
                .findByAccessTokenAndCabinActiveTrueAndEndedAtIsNull(cabinToken)
                .orElseThrow(() -> new RequestConflictException("No hay una estancia activa para este camarote"));
    }

    /**
     * Comprueba que los filtros de administración formen una combinación válida.
     *
     * @param startDate fecha inicial inclusiva
     * @param endDate fecha final inclusiva
     * @param cabinNumber número de camarote
     * @param categoryId identificador de categoría
     * @param subcategoryId identificador de subcategoría
     */
    private void validateAdminRequestFilters(
            LocalDate startDate,
            LocalDate endDate,
            Integer cabinNumber,
            Long categoryId,
            Long subcategoryId) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final");
        }
        if (cabinNumber != null && cabinNumber <= 0) {
            throw new IllegalArgumentException("El número de camarote debe ser positivo");
        }
        if (categoryId != null && categoryId < 0) {
            throw new IllegalArgumentException("La categoría no es válida");
        }
        if (subcategoryId != null && subcategoryId < 0) {
            throw new IllegalArgumentException("La subcategoría no es válida");
        }
        if (subcategoryId != null && categoryId == null) {
            throw new IllegalArgumentException("Selecciona una categoría para filtrar por subcategoría");
        }
        if (subcategoryId != null) {
            RequestSubcategoryEntity subcategory = subcategoryRepository.findById(subcategoryId)
                    .orElseThrow(() -> new IllegalArgumentException("La subcategoría no existe"));
            if (!Objects.equals(subcategory.getCategory().getCategoryId(), categoryId)) {
                throw new IllegalArgumentException("La subcategoría no pertenece a la categoría seleccionada");
            }
        }
    }

    private void validateRequest(ServiceRequestCreateDto request) {
        if (request == null || request.categoryId() == null || request.subcategoryId() == null) {
            throw new IllegalArgumentException("Categoría y subcategoría son obligatorias");
        }
        if (request.quantity() != null && request.quantity() < 1) {
            throw new IllegalArgumentException("La cantidad mínima es 1");
        }
    }

    private RequestCategoryDto mapCategory(RequestCategoryEntity category) {
        List<RequestSubcategoryDto> subcategories = category.getSubcategories().stream().filter(s -> Boolean.TRUE.equals(s.getActive()))
                .map(this::mapSubcategory).toList();
        return new RequestCategoryDto(category.getCategoryId(), category.getName(), category.getType(), category.getDescription(),
                category.getIcon(), category.getActive(), subcategories);
    }

    private void transition(ServiceRequestEntity request, String nextStatus) {
        LocalDateTime now = LocalDateTime.now();
        RequestStatusHistoryEntity history = new RequestStatusHistoryEntity();
        history.setServiceRequest(request);
        history.setPreviousStatus(request.getStatus());
        history.setNewStatus(nextStatus);
        history.setChangedAt(now);
        request.getStatusHistory().add(history);
        request.setStatus(nextStatus);
        request.setUpdatedAt(now);
    }

    private RequestSubcategoryDto mapSubcategory(RequestSubcategoryEntity subcategory) {
        return new RequestSubcategoryDto(subcategory.getSubcategoryId(), subcategory.getCategory().getCategoryId(),
                subcategory.getName(), subcategory.getDescription(), subcategory.getIcon(), subcategory.getActive());
    }
    private ServiceRequestDto mapRequest(ServiceRequestEntity request) {
        return new ServiceRequestDto(request.getServiceRequestId(), request.getCabin().getCabinNumber(), mapCategory(request.getCategory()),
                mapSubcategory(request.getSubcategory()), request.getQuantity(), request.getPreferredDelivery(), request.getStatus(),
                request.getCreatedAt(), request.getUpdatedAt(), request.getStatusHistory().stream()
                        .map(h -> new RequestStatusHistoryDto(h.getPreviousStatus(), h.getNewStatus(), h.getChangedAt())).toList());
    }

    private WorkerRequestDto mapWorkerRequest(ServiceRequestEntity request) {
        List<WorkerTaskProductDto> products = stockRepository
                .findAllBySubcategorySubcategoryId(request.getSubcategory().getSubcategoryId())
                .stream()
                .filter(StockEntity::getActive)
                .map(product -> new WorkerTaskProductDto(
                        product.getProductId(),
                        product.getName(),
                        product.getStockType(),
                        request.getQuantity()))
                .toList();
        return new WorkerRequestDto(
                request.getServiceRequestId(),
                request.getCabin().getCabinNumber(),
                request.getSubcategory().getName(),
                request.getSubcategory().getSubcategoryId(),
                request.getQuantity(),
                request.getDeliveredQuantity(),
                request.getPriority(),
                request.getAttemptCount(),
                request.getCannotCompleteReason(),
                request.getStatus(),
                products);
    }

    private AdminRequestDto mapAdminRequest(ServiceRequestEntity request) {
        WorkerEntity worker = request.getWorker();
        return new AdminRequestDto(
                request.getServiceRequestId(),
                request.getCabin().getCabinNumber(),
                request.getCategory().getName(),
                request.getCategory().getType(),
                request.getSubcategory().getName(),
                request.getSubcategory().getDescription(),
                request.getQuantity(),
                request.getPreferredDelivery(),
                request.getStatus(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                worker == null ? null : worker.getWorkerId(),
                worker == null ? null : worker.getUser().getUsername(),
                request.getPriority(),
                request.getAutomaticPriority(),
                request.getPriorityManuallyChanged(),
                request.getAttemptCount(),
                request.getDeliveredQuantity());
    }

    private WorkerEntity findWorker(Long workerId) {
        if (workerId == null || workerId <= 0) {
            throw new IllegalArgumentException("Selecciona un trabajador válido");
        }
        WorkerEntity worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId.toString()));
        boolean workerRole = worker.getUser().getRoles().stream()
                .anyMatch(role -> "ROLE_WORKER".equals(role.getName()));
        if (!workerRole) {
            throw new WorkerNotFoundException(workerId.toString());
        }
        return worker;
    }

    private WorkerEntity findWorkerByUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("El usuario autenticado no es válido");
        }
        return workerRepository.findByUserUsername(username)
                .orElseThrow(() -> new WorkerNotFoundException(username));
    }

    private void validateDepartment(String department) {
        if (!"HOUSEKEEPING".equals(department) && !"MANTENIMIENTO".equals(department)) {
            throw new IllegalArgumentException("Departamento no valido");
        }
    }

    private String normalizeDepartment(String department) {
        String normalized = department == null ? "" : department.trim().toUpperCase(Locale.ROOT);
        if ("HOUSEKEEPING".equals(normalized) || "MANTENIMIENTO".equals(normalized)) {
            return normalized;
        }
        return "HOUSEKEEPING";
    }

    private void validateDepartmentOfRequest(ServiceRequestEntity request, String department) {
        if (!department.equals(getDepartment(request))) {
            throw new IllegalArgumentException("La solicitud no pertenece al departamento indicado");
        }
    }

    private void validateWorker(ServiceRequestEntity request, WorkerEntity worker) {
        if (request.getWorker() == null
                || !Objects.equals(request.getWorker().getWorkerId(), worker.getWorkerId())) {
            throw new RequestConflictException("La solicitud esta asignada a otro trabajador");
        }
    }

    private String getDepartment(ServiceRequestEntity request) {
        RequestCategoryEntity category = request.getCategory();
        if ("SERVICE".equals(category.getType())
                || ("INCIDENT".equals(category.getType()) && "Limpieza".equals(category.getName()))) {
            return "HOUSEKEEPING";
        }
        if ("INCIDENT".equals(category.getType())) {
            return "MANTENIMIENTO";
        }
        throw new IllegalArgumentException("La categoria no pertenece a un departamento de trabajadores");
    }

    private String calculatePriority(RequestCategoryEntity category, RequestSubcategoryEntity subcategory) {
        String categoryName = category.getName() == null ? "" : category.getName().toLowerCase(Locale.ROOT);
        String subcategoryName = subcategory.getName() == null ? "" : subcategory.getName().toLowerCase(Locale.ROOT);
        String incidentText = (categoryName + " " + subcategoryName);
        if (incidentText.contains("fuga") || incidentText.contains("inund")
                || incidentText.contains("electric") || incidentText.contains("seguridad")
                || incidentText.contains("sin agua") || incidentText.contains("ducha")) {
            return "URGENTE";
        }
        if ("INCIDENT".equals(category.getType())) {
            return "ALTA";
        }
        if (incidentText.contains("limpieza") || incidentText.contains("toallas")
                || incidentText.contains("cama")) {
            return "NORMAL";
        }
        return "BAJA";
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String normalized = description.trim().replaceAll("\\s+", " ");
        return normalized.length() <= 255 ? normalized : normalized.substring(0, 255);
    }

}
