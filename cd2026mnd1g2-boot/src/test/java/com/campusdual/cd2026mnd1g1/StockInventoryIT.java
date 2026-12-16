package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.dto.LaundryMoveDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockMovementDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.model.entity.CabinEntity;
import com.campusdual.cd2026mnd1g1.model.entity.RequestSubcategoryEntity;
import com.campusdual.cd2026mnd1g1.model.entity.ServiceRequestEntity;
import com.campusdual.cd2026mnd1g1.model.exception.RequestConflictException;
import com.campusdual.cd2026mnd1g1.model.exception.StockInsufficientException;
import com.campusdual.cd2026mnd1g1.model.repository.CabinRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RequestSubcategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.ServiceRequestRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockMovementRepository;
import com.campusdual.cd2026mnd1g1.model.repository.StockRepository;
import com.campusdual.cd2026mnd1g1.model.repository.WorkerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StockInventoryIT {

    @Autowired
    private StockService stockService;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private StockMovementRepository movementRepository;

    @Autowired
    private RequestSubcategoryRepository subcategoryRepository;

    @Autowired
    private CabinRepository cabinRepository;

    @Autowired
    private ServiceRequestRepository requestRepository;

    @Autowired
    private WorkerRepository workerRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void housekeepingCanManageLaundryButWorkersCannotEditGeneralStock() throws Exception {
        StockProductDto product = createProduct("CONSUMABLE", 10, 2);
        StockProductDto reusable = createProduct("REUSABLE", 10, 2);
        String workerAuth = workerAuthorization();
        stockService.createMovement(reusable.productId(),
                movement("TO_LAUNDRY", 1, null, null, null), "admin");

        mockMvc.perform(get("/api/stock")
                        .header(HttpHeaders.AUTHORIZATION, workerAuth))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/stock")
                        .header(HttpHeaders.AUTHORIZATION, workerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Unauthorized product","stockType":"CONSUMABLE","initialUnits":1,
                                 "minimumStock":0,"description":null,"subcategoryId":null,
                                 "subcategoryIds":[],"idempotencyKey":"unauthorized-create"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/stock/" + product.productId())
                        .header(HttpHeaders.AUTHORIZATION, workerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Unauthorized update","description":null,"minimumStock":0,
                                 "subcategoryIds":[]}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/stock/laundry/move")
                        .header(HttpHeaders.AUTHORIZATION, workerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":%d,"fromState":"PENDING","toState":"WASHING",
                                 "quantity":1,"idempotencyKey":"housekeeping-laundry","reason":null}
                                """.formatted(reusable.productId())))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/stock/laundry/move")
                        .header(HttpHeaders.AUTHORIZATION, maintenanceAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":%d,"fromState":"WASHING","toState":"CLEAN",
                                 "quantity":1,"idempotencyKey":"maintenance-laundry","reason":null}
                                """.formatted(reusable.productId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/stock/" + product.productId() + "/movements")
                        .header(HttpHeaders.AUTHORIZATION, workerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"STOCK_ENTRY","quantity":1,"sourceState":null,
                                 "reason":null,"idempotencyKey":"unauthorized-entry","serviceRequestId":null}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void updatingSubcategoryPersistsWithoutChangingStockOrMovementHistory() throws Exception {
        var serviceSubcategories = subcategoryRepository.findAll().stream()
                .filter(row -> "SERVICE".equals(row.getCategory().getType()))
                .filter(row -> Boolean.TRUE.equals(row.getActive()))
                .limit(2)
                .toList();
        assertThat(serviceSubcategories).hasSize(2);
        var initialSubcategory = serviceSubcategories.get(0);
        var updatedSubcategory = serviceSubcategories.get(1);
        String creationKey = UUID.randomUUID().toString();
        stockService.createProduct(new StockCreateRequestDto(
                "Existing subcategory product " + creationKey,
                "CONSUMABLE",
                0,
                0,
                "Product sharing the target subcategory",
                updatedSubcategory.getSubcategoryId(),
                UUID.randomUUID().toString()), "admin");
        StockProductDto created = stockService.createProduct(new StockCreateRequestDto(
                "Subcategory edit product " + creationKey,
                "CONSUMABLE",
                17,
                3,
                "Product for subcategory persistence",
                initialSubcategory.getSubcategoryId(),
                UUID.randomUUID().toString()), "admin");
        int movementCount = movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                created.productId()).size();

        mockMvc.perform(put("/api/stock/" + created.productId())
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","description":"Product for subcategory persistence",
                                 "minimumStock":5,"subcategoryIds":[%d]}
                                """.formatted(created.name(), updatedSubcategory.getSubcategoryId())))
                .andExpect(status().isOk());

        StockProductDto reloaded = stockService.findStock().products().stream()
                .filter(product -> product.productId().equals(created.productId()))
                .findFirst()
                .orElseThrow();
        assertThat(reloaded.subcategoryId()).isEqualTo(updatedSubcategory.getSubcategoryId());
        assertThat(reloaded.subcategoryIds()).containsOnly(updatedSubcategory.getSubcategoryId());
        assertThat(reloaded.uds()).isEqualTo(17);
        assertThat(reloaded.warehouseUnits()).isEqualTo(17);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                created.productId())).hasSize(movementCount);
    }

    @Test
    void reusableInventoryMovesBetweenWarehouseLaundryAndDisposalWithHistory() {
        StockProductDto product = createProduct("REUSABLE", 100, 20);

        StockMovementCreateRequestDto toLaundry = movement(
                "TO_LAUNDRY", 15, null, null, null);
        StockMovementDto sent = stockService.createMovement(product.productId(), toLaundry, "admin");
        StockMovementDto repeated = stockService.createMovement(product.productId(), toLaundry, "admin");
        assertThat(repeated.movementId()).isEqualTo(sent.movementId());
        assertThat(stockRepository.findById(product.productId()).orElseThrow().getWarehouseUnits()).isEqualTo(85);
        assertThat(stockRepository.findById(product.productId()).orElseThrow().getLaundryUnits()).isEqualTo(15);
        assertThat(stockRepository.findById(product.productId()).orElseThrow().getUds()).isEqualTo(100);

        stockService.moveLaundry(laundryMove(product.productId(), "PENDING", "WASHING", 5), "admin");
        stockService.moveLaundry(laundryMove(product.productId(), "WASHING", "CLEAN", 5), "admin");
        stockService.moveLaundry(laundryMove(product.productId(), "CLEAN", "WAREHOUSE", 5), "admin");
        stockService.createMovement(product.productId(),
                movement("DISPOSAL", 5, "WAREHOUSE", "Deteriorado", null), "admin");

        var stored = stockRepository.findById(product.productId()).orElseThrow();
        assertThat(stored.getWarehouseUnits()).isEqualTo(85);
        assertThat(stored.getLaundryUnits()).isEqualTo(10);
        assertThat(stored.getUds()).isEqualTo(95);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                product.productId())).hasSize(6);
    }

    @Test
    void adminCanAdjustWarehouseQuantityAndKeepsLaundryUnitsAndMovementHistory() throws Exception {
        StockProductDto product = createProduct("REUSABLE", 20, 2);
        stockService.createMovement(product.productId(),
                movement("TO_LAUNDRY", 5, null, null, null), "admin");

        mockMvc.perform(post("/api/stock/" + product.productId() + "/movements")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"DISPOSAL","quantity":1,"sourceState":"WAREHOUSE",
                                 "reason":null,"idempotencyKey":"manual-stock-no-reason",
                                 "serviceRequestId":null}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/stock/" + product.productId() + "/movements")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"STOCK_ENTRY","quantity":3,"sourceState":null,
                                 "reason":null,"idempotencyKey":"manual-stock-add","serviceRequestId":null}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/stock/" + product.productId() + "/movements")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"DISPOSAL","quantity":19,"sourceState":"WAREHOUSE",
                                 "reason":"Recuento manual","idempotencyKey":"manual-stock-overdraw",
                                 "serviceRequestId":null}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/stock/" + product.productId() + "/movements")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"DISPOSAL","quantity":2,"sourceState":"WAREHOUSE",
                                 "reason":"Recuento manual","idempotencyKey":"manual-stock-remove",
                                 "serviceRequestId":null}
                                """))
                .andExpect(status().isCreated());

        var stored = stockRepository.findById(product.productId()).orElseThrow();
        assertThat(stored.getWarehouseUnits()).isEqualTo(16);
        assertThat(stored.getLaundryUnits()).isEqualTo(5);
        assertThat(stored.getUds()).isEqualTo(21);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                product.productId()))
                .extracting("movementType")
                .containsExactly("DISPOSAL", "STOCK_ENTRY", "TO_LAUNDRY", "STOCK_ENTRY");
    }

    @Test
    void laundryProcessesPartialQuantitiesAndReturnsCleanUnitsToWarehouseOnlyOnce() {
        StockProductDto product = createProduct("REUSABLE", 10, 1);
        stockService.createMovement(product.productId(),
                movement("TO_LAUNDRY", 8, null, null, null), "admin");

        StockProductDto inProgress = stockService.moveLaundry(
                laundryMove(product.productId(), "PENDING", "WASHING", 5), "admin");
        assertThat(inProgress.laundryPendingUnits()).isEqualTo(3);
        assertThat(inProgress.laundryWashingUnits()).isEqualTo(5);
        assertThat(inProgress.warehouseUnits()).isEqualTo(2);
        assertThat(inProgress.laundryUnits()).isEqualTo(8);

        assertThatThrownBy(() -> stockService.moveLaundry(
                laundryMove(product.productId(), "WASHING", "CLEAN", 4), "admin"))
                .isInstanceOf(RequestConflictException.class);
        StockProductDto clean = stockService.moveLaundry(
                laundryMove(product.productId(), "WASHING", "CLEAN", 5), "admin");
        assertThat(clean.laundryWashingUnits()).isZero();
        assertThat(clean.laundryCleanUnits()).isEqualTo(5);

        assertThatThrownBy(() -> stockService.moveLaundry(
                laundryMove(product.productId(), "CLEAN", "WAREHOUSE", 4), "admin"))
                .isInstanceOf(RequestConflictException.class);
        LaundryMoveDto returnToWarehouse = laundryMove(product.productId(), "CLEAN", "WAREHOUSE", 5);
        StockProductDto returned = stockService.moveLaundry(returnToWarehouse, "admin");
        StockProductDto repeated = stockService.moveLaundry(returnToWarehouse, "admin");

        assertThat(returned.warehouseUnits()).isEqualTo(7);
        assertThat(returned.laundryUnits()).isEqualTo(3);
        assertThat(returned.uds()).isEqualTo(10);
        assertThat(returned.laundryCleanUnits()).isZero();
        assertThat(repeated.warehouseUnits()).isEqualTo(7);
        assertThat(repeated.laundryUnits()).isEqualTo(3);
        assertThatThrownBy(() -> stockService.moveLaundry(
                laundryMove(product.productId(), "CLEAN", "WAREHOUSE", 5), "admin"))
                .isInstanceOf(StockInsufficientException.class);
        StockProductDto reloaded = stockService.findStock().products().stream()
                .filter(row -> row.productId().equals(product.productId()))
                .findFirst()
                .orElseThrow();
        assertThat(reloaded.warehouseUnits()).isEqualTo(7);
        assertThat(reloaded.laundryUnits()).isEqualTo(3);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                product.productId())).hasSize(5);
    }

    @Test
    void rejectsOperationsThatWouldCreateNegativeInventory() {
        StockProductDto product = createProduct("REUSABLE", 4, 1);
        StockMovementCreateRequestDto request = movement("TO_LAUNDRY", 5, null, null, null);

        assertThatThrownBy(() -> stockService.createMovement(product.productId(), request, "admin"))
                .isInstanceOf(StockInsufficientException.class);
        assertThat(stockRepository.findById(product.productId()).orElseThrow().getWarehouseUnits()).isEqualTo(4);
        assertThat(movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                product.productId())).hasSize(1);
    }

    @Test
    void consumableEntriesAndMinimumStockChangesArePersistedWithoutChangingTypeOrCounts() {
        StockProductDto product = createProduct("CONSUMABLE", 100, 100);
        assertThat(product.status()).isEqualTo("CORRECT");

        stockService.updateProduct(product.productId(),
                new StockUpdateRequestDto("Updated " + product.name(), "Updated description", 80));
        assertThat(stockService.findStock().products().stream()
                .filter(row -> row.productId().equals(product.productId()))
                .findFirst().orElseThrow().status()).isEqualTo("CORRECT");
        stockService.updateProduct(product.productId(),
                new StockUpdateRequestDto("Updated " + product.name(), "Updated description", 79));
        assertThat(stockService.findStock().products().stream()
                .filter(row -> row.productId().equals(product.productId()))
                .findFirst().orElseThrow().status()).isEqualTo("CORRECT");
        StockMovementDto entry = stockService.createMovement(product.productId(),
                movement("STOCK_ENTRY", 5, null, null, null), "admin");

        var stored = stockRepository.findById(product.productId()).orElseThrow();
        assertThat(stored.getName()).startsWith("Updated ");
        assertThat(stored.getMinimumStock()).isEqualTo(79);
        assertThat(stored.getStockType()).isEqualTo("CONSUMABLE");
        assertThat(stored.getUds()).isEqualTo(105);
        assertThat(stored.getWarehouseUnits()).isEqualTo(105);
        assertThat(stored.getLaundryUnits()).isZero();
        assertThat(entry.previousTotal()).isEqualTo(100);
        assertThat(entry.nextTotal()).isEqualTo(105);
    }

    @Test
    void rejectsLaundryMovementsForConsumables() {
        StockProductDto product = createProduct("CONSUMABLE", 5, 1);

        assertThatThrownBy(() -> stockService.createMovement(
                product.productId(), movement("TO_LAUNDRY", 1, null, null, null), "admin"))
                .isInstanceOf(RequestConflictException.class);
        assertThat(stockRepository.findById(product.productId()).orElseThrow().getUds()).isEqualTo(5);
    }

    @Test
    void preventsCaseInsensitiveDuplicateProductNames() {
        StockProductDto product = createProduct("CONSUMABLE", 3, 1);
        String key = UUID.randomUUID().toString();

        assertThatThrownBy(() -> stockService.createProduct(new StockCreateRequestDto(
                product.name().toUpperCase(),
                "CONSUMABLE",
                0,
                0,
                null,
                null,
                key), "admin"))
                .isInstanceOf(RequestConflictException.class);
    }

    @Test
    void workerCanRecordMultipleReusableMovementsOnTheActiveHousekeepingTask() {
        RequestSubcategoryEntity subcategory = subcategoryRepository.findAll().stream()
                .filter(row -> "SERVICE".equals(row.getCategory().getType())
                        && row.getCategory().getName().startsWith("Toallas y"))
                .findFirst()
                .orElseThrow();
        CabinEntity cabin = cabinRepository.findAll().getFirst();
        var worker = workerRepository.findByUserUsername("Laura Méndez").orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        ServiceRequestEntity request = new ServiceRequestEntity();
        request.setCabin(cabin);
        request.setCategory(subcategory.getCategory());
        request.setSubcategory(subcategory);
        request.setQuantity(2);
        request.setStatus("IN_PROGRESS");
        request.setWorker(worker);
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        ServiceRequestEntity persistedRequest = requestRepository.saveAndFlush(request);
        StockProductDto product = createProduct("REUSABLE", 30, 5);

        stockService.createMovement(product.productId(),
                movement("TO_LAUNDRY", 5, null, null, persistedRequest.getServiceRequestId()),
                "Laura Méndez",
                worker.getWorkerId());
        stockService.createMovement(product.productId(),
                movement("DISPOSAL", 1, "LAUNDRY", "Perdido", persistedRequest.getServiceRequestId()),
                "Laura Méndez",
                worker.getWorkerId());

        var stored = stockRepository.findById(product.productId()).orElseThrow();
        assertThat(stored.getWarehouseUnits()).isEqualTo(25);
        assertThat(stored.getLaundryUnits()).isEqualTo(4);
        assertThat(stored.getUds()).isEqualTo(29);
        var taskMovements = movementRepository.findAllByProductProductIdOrderByCreatedAtDescMovementIdDesc(
                        product.productId()).stream()
                .filter(movement -> persistedRequest.getServiceRequestId().equals(
                        movement.getServiceRequest() == null ? null
                                : movement.getServiceRequest().getServiceRequestId()))
                .toList();
        assertThat(taskMovements).hasSize(2);
        assertThat(taskMovements).allSatisfy(movement -> {
            assertThat(movement.getActorUsername()).isEqualTo("Laura Méndez");
            assertThat(movement.getWorker().getWorkerId()).isEqualTo(worker.getWorkerId());
        });
    }

    private StockProductDto createProduct(String type, int initialUnits, int minimumStock) {
        String key = UUID.randomUUID().toString();
        return stockService.createProduct(new StockCreateRequestDto(
                "Integration product " + key,
                type,
                initialUnits,
                minimumStock,
                "Test product",
                null,
                key), "admin");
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

    private LaundryMoveDto laundryMove(Long productId, String from, String to, int quantity) {
        return new LaundryMoveDto(
                productId, from, to, quantity, UUID.randomUUID().toString(), null);
    }

    private String workerAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "Laura Méndez:worker1234".getBytes(StandardCharsets.UTF_8));
    }

    private String maintenanceAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "Daniel Rodríguez:worker1234".getBytes(StandardCharsets.UTF_8));
    }

    private String adminAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "admin:admin1234".getBytes(StandardCharsets.UTF_8));
    }
}
