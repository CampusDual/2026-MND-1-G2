package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.dto.StockMovementCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.TaskProductDestinationDto;
import com.campusdual.cd2026mnd1g1.api.dto.TaskResolutionDto;
import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.model.entity.CabinEntity;
import com.campusdual.cd2026mnd1g1.model.entity.RequestSubcategoryEntity;
import com.campusdual.cd2026mnd1g1.model.entity.ServiceRequestEntity;
import com.campusdual.cd2026mnd1g1.model.entity.StockEntity;
import com.campusdual.cd2026mnd1g1.model.exception.StockInsufficientException;
import com.campusdual.cd2026mnd1g1.model.exception.RequestConflictException;
import com.campusdual.cd2026mnd1g1.model.repository.CabinRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RequestSubcategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.ServiceRequestRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockMovementRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockRepository;
import com.campusdual.cd2026mnd1g1.model.repository.WorkerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class StockAssignmentIT {

    @Autowired
    private RequestService requestService;

    @Autowired
    private StockService stockService;

    @Autowired
    private RequestSubcategoryRepository subcategoryRepository;

    @Autowired
    private CabinRepository cabinRepository;

    @Autowired
    private ServiceRequestRepository requestRepository;

    @Autowired
    private StockMovementRepository movementRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private WorkerRepository workerRepository;

    private RequestSubcategoryEntity serviceSubcategory;
    private RequestSubcategoryEntity incidentSubcategory;
    private CabinEntity cabin;
    private Long workerId;

    @BeforeEach
    void setUp() {
        serviceSubcategory = subcategoryRepository.findAll().stream()
                .filter(subcategory -> "SERVICE".equals(subcategory.getCategory().getType())
                        && "Productos de cortesía".equals(subcategory.getCategory().getName()))
                .findFirst()
                .orElseThrow();
        incidentSubcategory = subcategoryRepository.findAll().stream()
                .filter(subcategory -> "INCIDENT".equals(subcategory.getCategory().getType()))
                .findFirst()
                .orElseThrow();
        cabin = cabinRepository.findAll().getFirst();
        workerId = workerRepository.findByUserUsername("Laura Méndez").orElseThrow().getWorkerId();

        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                        serviceSubcategory.getSubcategoryId())
                .orElseThrow();
        stock.setUds(500);
        stock.setWarehouseUnits(500);
        stock.setLaundryUnits(0);
        stockRepository.saveAndFlush(stock);
    }

    @Test
    void assignmentKeepsStockUntilTheConsumableIsDelivered() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 3);

        requestService.assign(request.getServiceRequestId(), workerId);
        assertThat(stockRepository.findBySubcategorySubcategoryId(
                serviceSubcategory.getSubcategoryId()).orElseThrow().getUds()).isEqualTo(500);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);
        requestService.resolve(request.getServiceRequestId(), "HOUSEKEEPING", workerId, "Laura Méndez");

        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                        serviceSubcategory.getSubcategoryId())
                .orElseThrow();
        assertThat(stock.getUds()).isEqualTo(497);
    }

    @Test
    void consumesTheActualConsumableDeliveryEvenWhenItExceedsTheRequest() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 2);
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                serviceSubcategory.getSubcategoryId()).orElseThrow();
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);

        requestService.resolveWithDestinations(
                request.getServiceRequestId(),
                "HOUSEKEEPING",
                workerId,
                "Laura Méndez",
                new TaskResolutionDto(4, 0,
                        List.of(new TaskProductDestinationDto(stock.getProductId(), 4, 0, 0, 0)),
                        UUID.randomUUID().toString()));

        ServiceRequestEntity resolved = requestRepository.findById(request.getServiceRequestId()).orElseThrow();
        assertThat(resolved.getQuantity()).isEqualTo(2);
        assertThat(resolved.getDeliveredQuantity()).isEqualTo(4);
        assertThat(stockRepository.findById(stock.getProductId()).orElseThrow().getUds()).isEqualTo(496);
        assertThat(movementRepository.findAllByServiceRequestServiceRequestId(request.getServiceRequestId()))
                .filteredOn(movement -> "CONSUMPTION".equals(movement.getMovementType()))
                .extracting("quantity")
                .containsExactly(4);
    }

    @Test
    void rejectsCollectionAndDisposalForConsumables() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 2);
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                serviceSubcategory.getSubcategoryId()).orElseThrow();
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> requestService.resolveWithDestinations(
                        request.getServiceRequestId(),
                        "HOUSEKEEPING",
                        workerId,
                        "Laura Méndez",
                        new TaskResolutionDto(2, 1,
                                List.of(new TaskProductDestinationDto(stock.getProductId(), 2, 1, 0, 1)),
                                UUID.randomUUID().toString())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("consumibles no admiten recogida");

        assertThat(requestRepository.findById(request.getServiceRequestId()).orElseThrow().getStatus())
                .isEqualTo("IN_PROGRESS");
        assertThat(stockRepository.findById(stock.getProductId()).orElseThrow().getUds()).isEqualTo(500);
        assertThat(movementRepository.findAllByServiceRequestServiceRequestId(request.getServiceRequestId()))
                .isEmpty();
    }

    @Test
    void allowsCollectingMoreReusableUnitsThanRequestedWhenTheyAreInUse() {
        RequestSubcategoryEntity reusableSubcategory = subcategoryRepository.findAll().stream()
                .filter(subcategory -> "SERVICE".equals(subcategory.getCategory().getType())
                        && subcategory.getCategory().getName().startsWith("Toallas y"))
                .findFirst()
                .orElseThrow();
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                reusableSubcategory.getSubcategoryId()).orElseThrow();
        stock.setInUseUnits(2);
        stockRepository.saveAndFlush(stock);
        ServiceRequestEntity request = createRequest(reusableSubcategory, 2);
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);

        requestService.resolveWithDestinations(
                request.getServiceRequestId(),
                "HOUSEKEEPING",
                workerId,
                "Laura Méndez",
                new TaskResolutionDto(2, 4,
                        List.of(new TaskProductDestinationDto(stock.getProductId(), 2, 4, 4, 0)),
                        UUID.randomUUID().toString()));

        ServiceRequestEntity resolved = requestRepository.findById(request.getServiceRequestId()).orElseThrow();
        StockEntity updatedStock = stockRepository.findById(stock.getProductId()).orElseThrow();
        assertThat(resolved.getQuantity()).isEqualTo(2);
        assertThat(resolved.getDeliveredQuantity()).isEqualTo(2);
        assertThat(updatedStock.getInUseUnits()).isZero();
        assertThat(updatedStock.getLaundryPendingUnits()).isEqualTo(4);
        assertThat(updatedStock.getUds()).isEqualTo(502);
        assertThat(movementRepository.findAllByServiceRequestServiceRequestId(request.getServiceRequestId()))
                .extracting("quantity")
                .containsExactlyInAnyOrder(2, 4);
    }

    @Test
    void allowsCollectingRoomStockAcrossLaundryAndDisposalDestinations() {
        RequestSubcategoryEntity reusableSubcategory = subcategoryRepository.findAll().stream()
                .filter(subcategory -> "SERVICE".equals(subcategory.getCategory().getType())
                        && "Toalla de baño.".equals(subcategory.getName()))
                .findFirst()
                .orElseThrow();
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                reusableSubcategory.getSubcategoryId()).orElseThrow();
        stock.setUds(500);
        stock.setWarehouseUnits(500);
        stock.setLaundryUnits(0);
        stock.setLaundryPendingUnits(0);
        stock.setLaundryWashingUnits(0);
        stock.setLaundryCleanUnits(0);
        stock.setInUseUnits(0);
        stockRepository.saveAndFlush(stock);

        ServiceRequestEntity request = createRequest(reusableSubcategory, 3);
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);
        requestService.resolveWithDestinations(
                request.getServiceRequestId(),
                "HOUSEKEEPING",
                workerId,
                "Laura Méndez",
                new TaskResolutionDto(3, 4,
                        List.of(new TaskProductDestinationDto(stock.getProductId(), 3, 4, 3, 1)),
                        UUID.randomUUID().toString()));

        ServiceRequestEntity resolved = requestRepository.findById(request.getServiceRequestId()).orElseThrow();
        StockEntity updatedStock = stockRepository.findById(stock.getProductId()).orElseThrow();
        assertThat(resolved.getQuantity()).isEqualTo(3);
        assertThat(resolved.getDeliveredQuantity()).isEqualTo(3);
        assertThat(updatedStock.getInUseUnits()).isZero();
        assertThat(updatedStock.getLaundryPendingUnits()).isEqualTo(3);
        assertThat(updatedStock.getLaundryUnits()).isEqualTo(3);
        assertThat(updatedStock.getUds()).isEqualTo(500);
        assertThat(updatedStock.getWarehouseUnits()).isEqualTo(497);
        assertThat(movementRepository.findAllByServiceRequestServiceRequestId(request.getServiceRequestId()))
                .extracting("quantity")
                .containsExactly(3, 3, 1);
    }

    @Test
    void workerTaskQueriesResolveTheAuthenticatedWorkersProfileInsteadOfAcceptingAnotherWorkerId() {
        ServiceRequestEntity lauraRequest = createRequest(serviceSubcategory, 1);
        ServiceRequestEntity danielRequest = createRequest(serviceSubcategory, 1);
        Long danielWorkerId = workerRepository.findByUserUsername("Daniel Rodríguez")
                .orElseThrow().getWorkerId();
        requestService.assign(lauraRequest.getServiceRequestId(), workerId);
        requestService.assign(danielRequest.getServiceRequestId(), danielWorkerId);

        var currentWorker = requestService.findCurrentWorker("Laura Méndez");
        var lauraTasks = requestService.findAssignedByDepartmentForUser(
                "HOUSEKEEPING", "Laura Méndez");

        assertThat(currentWorker.workerId()).isEqualTo(workerId);
        assertThat(lauraTasks).extracting("serviceRequestId")
                .containsExactly(lauraRequest.getServiceRequestId())
                .doesNotContain(danielRequest.getServiceRequestId());
    }

    @Test
    void explicitConsumptionIsNotAppliedAgainWhenTheRequestIsResolved() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 10);
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                serviceSubcategory.getSubcategoryId()).orElseThrow();
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);

        stockService.createMovement(stock.getProductId(), movement(
                "CONSUMPTION", 8, null, null, request.getServiceRequestId()),
                "Laura Méndez", workerId);
        assertThat(stockRepository.findById(stock.getProductId()).orElseThrow().getUds()).isEqualTo(492);

        requestService.resolveWithDestinations(
                request.getServiceRequestId(),
                "HOUSEKEEPING",
                workerId,
                "Laura Méndez",
                new TaskResolutionDto(8, 0,
                        List.of(new TaskProductDestinationDto(stock.getProductId(), 8, 0, 0, 0)),
                        UUID.randomUUID().toString()));

        assertThat(stockRepository.findById(stock.getProductId()).orElseThrow().getUds()).isEqualTo(492);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                        stock.getProductId()).stream()
                .filter(movement -> request.getServiceRequestId().equals(
                        movement.getServiceRequest() == null ? null
                                : movement.getServiceRequest().getServiceRequestId())))
                .hasSize(1);
    }

    @Test
    void rejectsInsufficientStockAtDeliveryWithoutChangingRequestOrStock() {
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                        serviceSubcategory.getSubcategoryId())
                .orElseThrow();
        stock.setUds(2);
        stock.setWarehouseUnits(2);
        stockRepository.saveAndFlush(stock);
        ServiceRequestEntity request = createRequest(serviceSubcategory, 3);

        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> requestService.resolve(
                        request.getServiceRequestId(), "HOUSEKEEPING", workerId, "Laura Méndez"))
                .isInstanceOf(StockInsufficientException.class)
                .hasMessageContaining("disponibles 2")
                .hasMessageContaining("solicitadas 3");

        assertThat(requestRepository.findById(request.getServiceRequestId()).orElseThrow().getStatus())
                .isEqualTo("IN_PROGRESS");
        assertThat(stockRepository.findBySubcategorySubcategoryId(
                        serviceSubcategory.getSubcategoryId()).orElseThrow().getUds())
                .isEqualTo(2);
    }

    @Test
    void rejectsDeliveryAboveAvailableStockEvenWhenItExceedsTheRequestedQuantity() {
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                serviceSubcategory.getSubcategoryId()).orElseThrow();
        stock.setUds(2);
        stock.setWarehouseUnits(2);
        stockRepository.saveAndFlush(stock);
        ServiceRequestEntity request = createRequest(serviceSubcategory, 2);
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> requestService.resolveWithDestinations(
                        request.getServiceRequestId(),
                        "HOUSEKEEPING",
                        workerId,
                        "Laura Méndez",
                        new TaskResolutionDto(3, 0,
                                List.of(new TaskProductDestinationDto(stock.getProductId(), 3, 0, 0, 0)),
                                UUID.randomUUID().toString())))
                .isInstanceOf(StockInsufficientException.class)
                .hasMessageContaining("disponibles 2")
                .hasMessageContaining("solicitadas 3");

        assertThat(requestRepository.findById(request.getServiceRequestId()).orElseThrow().getStatus())
                .isEqualTo("IN_PROGRESS");
        assertThat(stockRepository.findById(stock.getProductId()).orElseThrow().getUds()).isEqualTo(2);
    }

    @Test
    void assignsIncidentRequestWithoutStockProduct() {
        ServiceRequestEntity request = createRequest(incidentSubcategory, 3);

        requestService.assign(request.getServiceRequestId(), workerId);

        assertThat(requestRepository.findById(request.getServiceRequestId()).orElseThrow().getStatus())
                .isEqualTo("ASSIGNED");
        assertThat(stockRepository.findBySubcategorySubcategoryId(
                        incidentSubcategory.getSubcategoryId()))
                .isEmpty();
    }

    @Test
    void doesNotDecrementStockWhenAssignmentIsRepeated() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 3);
        requestService.assign(request.getServiceRequestId(), workerId);

        requestService.assign(request.getServiceRequestId(), workerId);

        assertThat(stockRepository.findBySubcategorySubcategoryId(
                        serviceSubcategory.getSubcategoryId()).orElseThrow().getUds())
                        .isEqualTo(500);
        assertThat(requestRepository.findById(request.getServiceRequestId()).orElseThrow()
                        .getStatusHistory()).hasSize(1);
    }

    @Test
    void repairsPendingRequestAlreadyLinkedToWorker() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 1);
        request.setWorker(workerRepository.findById(workerId).orElseThrow());
        requestRepository.saveAndFlush(request);

        requestService.assign(request.getServiceRequestId(), workerId);

        assertThat(requestRepository.findById(request.getServiceRequestId()).orElseThrow().getStatus())
                .isEqualTo("ASSIGNED");
        assertThat(requestService.findAssignedByDepartment("HOUSEKEEPING", workerId))
                .anySatisfy(workerRequest -> {
                    assertThat(workerRequest.serviceRequestId()).isEqualTo(request.getServiceRequestId());
                    assertThat(workerRequest.status()).isEqualTo("ASSIGNED");
                });
    }

    @Test
    void doesNotConsumeTwiceWhenAResolvedRequestIsRepeated() {
        ServiceRequestEntity request = createRequest(serviceSubcategory, 3);
        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);
        requestService.resolve(request.getServiceRequestId(), "HOUSEKEEPING", workerId, "Laura Méndez");

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> requestService.resolve(
                request.getServiceRequestId(), "HOUSEKEEPING", workerId, "Laura Méndez"))
                .isInstanceOf(RequestConflictException.class);
        assertThat(stockRepository.findBySubcategorySubcategoryId(
                serviceSubcategory.getSubcategoryId()).orElseThrow().getUds()).isEqualTo(497);
    }

    @Test
    void resolvingAReusableProductRequestTracksDeliveryAndUnitsInUse() {
        RequestSubcategoryEntity reusableSubcategory = subcategoryRepository.findAll().stream()
                .filter(subcategory -> "SERVICE".equals(subcategory.getCategory().getType())
                        && subcategory.getCategory().getName().startsWith("Toallas y"))
                .findFirst()
                .orElseThrow();
        StockEntity stock = stockRepository.findBySubcategorySubcategoryId(
                reusableSubcategory.getSubcategoryId()).orElseThrow();
        assertThat(stock.getStockType()).isEqualTo("REUSABLE");
        ServiceRequestEntity request = createRequest(reusableSubcategory, 2);

        requestService.assign(request.getServiceRequestId(), workerId);
        requestService.start(request.getServiceRequestId(), "HOUSEKEEPING", workerId);
        requestService.resolve(request.getServiceRequestId(), "HOUSEKEEPING", workerId, "Laura Méndez");

        StockEntity updatedStock = stockRepository.findById(stock.getProductId()).orElseThrow();
        assertThat(updatedStock.getUds()).isEqualTo(498);
        assertThat(updatedStock.getInUseUnits()).isEqualTo(2);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                stock.getProductId()).stream()
                .filter(movement -> request.getServiceRequestId().equals(
                        movement.getServiceRequest() == null ? null
                                : movement.getServiceRequest().getServiceRequestId())))
                .extracting("movementType")
                .containsExactly("DELIVERY_TO_CABIN");
    }

    @Test
    void housekeepingRequestsUsePhysicalProductsAndCleaningServicesHaveNoStockAssociation() {
        Map<String, String> expectedProducts = Map.ofEntries(
                Map.entry("Toalla de baño.", "Toalla de baño"),
                Map.entry("Toalla de mano.", "Toalla de mano"),
                Map.entry("Alfombrilla de baño.", "Alfombrilla de baño"),
                Map.entry("Albornoz.", "Albornoz"),
                Map.entry("Almohada adicional.", "Almohadas"),
                Map.entry("Manta adicional.", "Mantas"),
                Map.entry("Cambio de sábanas.", "Sábanas"),
                Map.entry("Cambio de funda de almohada.", "Fundas de almohada"),
                Map.entry("Gel.", "Gel"),
                Map.entry("Champú.", "Champú"),
                Map.entry("Jabón.", "Jabón"),
                Map.entry("Papel higiénico.", "Papel higiénico"),
                Map.entry("Kit dental.", "Kit dental"),
                Map.entry("Perchas.", "Perchas"),
                Map.entry("Bolsas de lavandería.", "Bolsas de lavandería"));

        for (Map.Entry<String, String> expected : expectedProducts.entrySet()) {
            RequestSubcategoryEntity subcategory = findServiceSubcategory(expected.getKey());
            assertThat(stockRepository.findAllBySubcategorySubcategoryId(
                    subcategory.getSubcategoryId()))
                    .extracting(StockEntity::getName)
                    .containsExactly(expected.getValue());
        }

        for (String serviceName : new String[]{
                "Limpieza adicional del camarote.",
                "Repaso del baño.",
                "Retirada de basura.",
                "Cambio de papeleras.",
                "Otros productos de cortesía disponibles."}) {
            RequestSubcategoryEntity subcategory = findServiceSubcategory(serviceName);
            assertThat(stockRepository.findAllBySubcategorySubcategoryId(
                    subcategory.getSubcategoryId()))
                    .isEmpty();
            assertThat(stockRepository.findBySubcategorySubcategoryId(
                    subcategory.getSubcategoryId()))
                    .isEmpty();
        }
    }

    private RequestSubcategoryEntity findServiceSubcategory(String name) {
        return subcategoryRepository.findAll().stream()
                .filter(subcategory -> "SERVICE".equals(subcategory.getCategory().getType())
                        && name.equals(subcategory.getName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Falta la subcategoría de servicio " + name));
    }

    private ServiceRequestEntity createRequest(RequestSubcategoryEntity subcategory, int quantity) {
        LocalDateTime now = LocalDateTime.now();
        ServiceRequestEntity request = new ServiceRequestEntity();
        request.setCabin(cabin);
        request.setCategory(subcategory.getCategory());
        request.setSubcategory(subcategory);
        request.setQuantity(quantity);
        request.setPreferredDelivery("ASAP");
        request.setStatus("PENDING");
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        return requestRepository.saveAndFlush(request);
    }

    private StockMovementCreateRequestDto movement(
            String type,
            int quantity,
            String source,
            String reason,
            Long serviceRequestId) {
        return new StockMovementCreateRequestDto(
                type, quantity, source, reason, UUID.randomUUID().toString(), serviceRequestId);
    }
}
