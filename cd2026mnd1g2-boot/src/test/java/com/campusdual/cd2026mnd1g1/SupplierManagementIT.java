package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.dto.ProductSupplierLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockProductDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierLocationCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderLineRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductUpdateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierProductsLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierUpsertRequestDto;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.api.service.SupplierService;
import com.campusdual.cd2026mnd1g1.api.service.SupplierOrderService;
import com.campusdual.cd2026mnd1g1.model.exception.SupplierConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SupplierManagementIT {
    @Autowired
    private SupplierService supplierService;

    @Autowired
    private StockService stockService;

    @Autowired
    private SupplierOrderService supplierOrderService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void firstProductsInAnEmptyStockReceivePositiveConsecutiveIds() {
        jdbcTemplate.update("DELETE FROM product_suppliers");
        jdbcTemplate.update("DELETE FROM stock_movements");
        jdbcTemplate.update("DELETE FROM stock_subcategories");
        jdbcTemplate.update("DELETE FROM stock");
        jdbcTemplate.execute("ALTER TABLE stock ALTER COLUMN product_id RESTART WITH 1");

        StockProductDto first = createProduct();
        StockProductDto second = createProduct();

        assertThat(first.productId()).isEqualTo(1L);
        assertThat(second.productId()).isEqualTo(2L);
    }

    @Test
    void migratedStockHasNoZeroIdAndCanLinkTheBathTowelProduct() {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stock WHERE product_id = 0", Integer.class)).isZero();
        var supplier = createSupplier("Proveedor Toalla");
        StockProductDto towel = createProduct("Toalla de baño");

        supplierService.linkSupplier(towel.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), new BigDecimal("4.80"), null));

        assertThat(towel.productId()).isPositive();
        assertThat(supplierService.findSupplierProducts(supplier.supplierId()))
                .singleElement()
                .satisfies(link -> assertThat(link.productId()).isEqualTo(towel.productId()));
    }

    @Test
    void supplierAndProductViewsShareTheSamePricedRelationship() throws Exception {
        var supplier = createSupplier("Proveedor compartido");
        StockProductDto product = createProduct();

        supplierService.linkProducts(supplier.supplierId(), new SupplierProductsLinkRequestDto(List.of(
                new SupplierProductLinkRequestDto(product.productId(), new BigDecimal("4.80"), "REF-1"))));
        assertThat(supplierService.findSupplierProducts(supplier.supplierId()))
                .singleElement()
                .satisfies(link -> {
                    assertThat(link.productId()).isEqualTo(product.productId());
                    assertThat(link.unitPrice()).isEqualByComparingTo("4.80");
                });
        assertThat(supplierService.findProductSuppliers(product.productId()))
                .extracting(link -> link.supplierId())
                .containsExactly(supplier.supplierId());

        supplierService.updateProductLink(
                supplier.supplierId(),
                product.productId(),
                new SupplierProductUpdateRequestDto(new BigDecimal("5.10"), "REF-2"));
        assertThat(supplierService.findProductSuppliers(product.productId()).getFirst().unitPrice())
                .isEqualByComparingTo("5.10");

        var secondSupplier = createSupplier("Proveedor desde Stock");
        mockMvc.perform(post("/api/stock/" + product.productId() + "/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"supplierId":%d,"unitPrice":6.25,"supplierReference":"STOCK-REF"}
                                """.formatted(secondSupplier.supplierId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(product.productId()));

        assertThat(supplierService.findSupplierProducts(secondSupplier.supplierId()))
                .singleElement()
                .satisfies(link -> assertThat(link.productId()).isEqualTo(product.productId()));
        assertThat(supplierService.findSuppliers().totalLinkedProducts()).isGreaterThanOrEqualTo(1);
        assertThat(supplierService.findSuppliers().totalRelationships()).isGreaterThanOrEqualTo(2);
        mockMvc.perform(get("/api/stock/" + product.productId() + "/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unitPrice").value(5.10))
                .andExpect(jsonPath("$[1].unitPrice").value(6.25));
        mockMvc.perform(delete("/api/stock/" + product.productId() + "/suppliers/" + secondSupplier.supplierId())
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isNoContent());
        assertThat(supplierService.findSupplierProducts(secondSupplier.supplierId())).isEmpty();
    }

    @Test
    void duplicateLinksAreRejectedAndUnlinkingPreservesBothRecords() {
        var supplier = createSupplier("Proveedor relación");
        StockProductDto product = createProduct();
        SupplierProductLinkRequestDto relationship =
                new SupplierProductLinkRequestDto(product.productId(), new BigDecimal("3.45"), null);
        supplierService.linkProducts(supplier.supplierId(), new SupplierProductsLinkRequestDto(List.of(relationship)));

        assertThatThrownBy(() -> supplierService.linkProducts(
                supplier.supplierId(), new SupplierProductsLinkRequestDto(List.of(relationship))))
                .isInstanceOf(SupplierConflictException.class);

        supplierService.unlinkProduct(supplier.supplierId(), product.productId());
        assertThat(supplierService.findSupplierProducts(supplier.supplierId())).isEmpty();
        assertThat(supplierService.findProductSuppliers(product.productId())).isEmpty();
        assertThat(supplierService.findSupplier(supplier.supplierId()).name()).isEqualTo(supplier.name());

        supplierService.linkSupplier(product.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), new BigDecimal("3.60"), null));
        assertThat(supplierService.findProductSuppliers(product.productId())).hasSize(1);
        assertThat(supplierService.findSupplierProducts(supplier.supplierId()).getFirst().unitPrice())
                .isEqualByComparingTo("3.60");
    }

    @Test
    void locationsAreManagedSeparatelyAndSupplierWritesRequireAdmin() throws Exception {
        var supplier = createSupplier("Proveedor localizaciones");
        var updatedSupplier = supplierService.updateSupplier(
                supplier.supplierId(),
                new SupplierUpsertRequestDto("Proveedor actualizado", "contacto@example.com",
                        "+34 900 000 000", "Persona de contacto", true));
        assertThat(updatedSupplier.name()).isEqualTo("Proveedor actualizado");
        assertThat(updatedSupplier.email()).isEqualTo("contacto@example.com");
        var location = supplierService.addLocation(
                supplier.supplierId(), new SupplierLocationCreateRequestDto("Puerto de Vigo"));
        assertThat(supplierService.findSupplier(supplier.supplierId()).locations())
                .extracting(row -> row.locationName())
                .containsExactly("Puerto de Vigo");

        supplierService.removeLocation(supplier.supplierId(), location.locationId());
        assertThat(supplierService.findSupplier(supplier.supplierId()).locations()).isEmpty();

        mockMvc.perform(post("/api/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, workerAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"No autorizado","email":null,"phone":null,
                                 "contactPerson":null,"active":true}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Proveedor inválido","email":"correo-no-valido",
                                 "phone":null,"contactPerson":null,"active":true}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void receivingAnOrderAddsWarehouseStockOnceAndPersistsReceiptMovement() throws Exception {
        var supplier = createSupplier("Proveedor recepción");
        StockProductDto product = createProduct("Producto recepción", 20, 100);
        supplierService.linkSupplier(product.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), new BigDecimal("3.50"), null));
        var order = supplierOrderService.createOrder(new SupplierOrderCreateRequestDto(
                supplier.supplierId(),
                List.of(new SupplierOrderLineRequestDto(product.productId(), 100))));

        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(product.productId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.uds()).isEqualTo(20);
                    assertThat(row.pendingOrderUnits()).isEqualTo(100);
                    assertThat(row.status()).isEqualTo("ORDERED");
                });

        mockMvc.perform(post("/api/supplier-orders/" + order.orderId() + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Recibido"))
                .andExpect(jsonPath("$.receivedAt").isNotEmpty());
        var receivedOrder = supplierOrderService.findAllOrders().stream()
                .filter(row -> row.orderId().equals(order.orderId()))
                .findFirst()
                .orElseThrow();
        assertThat(receivedOrder.status()).isEqualTo("Recibido");
        assertThat(receivedOrder.receivedAt()).isNotNull();
        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(product.productId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.uds()).isEqualTo(120);
                    assertThat(row.warehouseUnits()).isEqualTo(120);
                    assertThat(row.pendingOrderUnits()).isZero();
                    assertThat(row.status()).isEqualTo("CORRECT");
                });
        assertThat(stockService.findMovements(product.productId()))
                .filteredOn(movement -> order.orderId().equals(movement.supplierOrderId()))
                .singleElement()
                .satisfies(movement -> {
                    assertThat(movement.movementType()).isEqualTo("ORDER_RECEIPT");
                    assertThat(movement.quantity()).isEqualTo(100);
                    assertThat(movement.actorUsername()).isEqualTo("admin");
                    assertThat(movement.previousWarehouse()).isEqualTo(20);
                    assertThat(movement.nextWarehouse()).isEqualTo(120);
                });

        assertThatThrownBy(() -> supplierOrderService.receiveOrder(order.orderId(), "admin"))
                .isInstanceOf(SupplierConflictException.class);
        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(product.productId()))
                .singleElement()
                .satisfies(row -> assertThat(row.uds()).isEqualTo(120));
    }

    @Test
    void receiptCanBeUndoneAndRepeatedWithoutDuplicatingStock() throws Exception {
        var supplier = createSupplier("Proveedor reversión");
        StockProductDto product = createProduct("Producto reversión", 20, 100);
        supplierService.linkSupplier(product.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), new BigDecimal("3.50"), null));
        var order = supplierOrderService.createOrder(new SupplierOrderCreateRequestDto(
                supplier.supplierId(),
                List.of(new SupplierOrderLineRequestDto(product.productId(), 100))));
        String receivePath = "/api/supplier-orders/" + order.orderId() + "/receive";
        String undoPath = "/api/supplier-orders/" + order.orderId() + "/undo-receipt";

        mockMvc.perform(post(receivePath).header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Recibido"));
        assertStock(product.productId(), 120, 0);

        mockMvc.perform(post(undoPath).header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Pendiente"))
                .andExpect(jsonPath("$.receivedAt").isEmpty());
        assertStock(product.productId(), 20, 100);

        mockMvc.perform(post(undoPath).header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isConflict());
        assertStock(product.productId(), 20, 100);

        mockMvc.perform(post(receivePath).header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Recibido"));
        assertStock(product.productId(), 120, 0);
        assertThat(stockService.findMovements(product.productId()))
                .filteredOn(movement -> order.orderId().equals(movement.supplierOrderId()))
                .extracting(movement -> movement.movementType())
                .containsExactlyInAnyOrder("ORDER_RECEIPT", "ORDER_RECEIPT_REVERSAL", "ORDER_RECEIPT");
    }

    @Test
    void activeOrdersAreSummedAndCancellationRemovesOnlyItsPendingUnits() {
        var supplier = createSupplier("Proveedor pedidos pendientes");
        StockProductDto product = createProduct("Producto pedidos pendientes", 20, 100);
        supplierService.linkSupplier(product.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), new BigDecimal("2.50"), null));
        var firstOrder = supplierOrderService.createOrder(new SupplierOrderCreateRequestDto(
                supplier.supplierId(),
                List.of(new SupplierOrderLineRequestDto(product.productId(), 30))));
        var secondOrder = supplierOrderService.createOrder(new SupplierOrderCreateRequestDto(
                supplier.supplierId(),
                List.of(new SupplierOrderLineRequestDto(product.productId(), 70))));

        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(product.productId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.uds()).isEqualTo(20);
                    assertThat(row.pendingOrderUnits()).isEqualTo(100);
                });

        supplierOrderService.receiveOrder(firstOrder.orderId(), "admin");
        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(product.productId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.uds()).isEqualTo(50);
                    assertThat(row.pendingOrderUnits()).isEqualTo(70);
                    assertThat(row.status()).isEqualTo("ORDERED");
                });
        supplierOrderService.updateOrder(secondOrder.orderId(),
                new SupplierOrderUpdateRequestDto("Cancelado", null));
        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(product.productId()))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.uds()).isEqualTo(50);
                    assertThat(row.pendingOrderUnits()).isZero();
                    assertThat(row.status()).isEqualTo("REORDER");
                });
    }

    @Test
    void receivingEndpointIsRestrictedToAdministrators() throws Exception {
        mockMvc.perform(post("/api/supplier-orders/999999/receive")
                        .header(HttpHeaders.AUTHORIZATION, workerAuthorization()))
                .andExpect(status().isForbidden());
    }

    @Test
    void cancelledOrderCannotBeReceivedOrReversed() throws Exception {
        var supplier = createSupplier("Proveedor pedido cancelado");
        StockProductDto product = createProduct("Producto pedido cancelado", 20, 100);
        supplierService.linkSupplier(product.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), new BigDecimal("3.50"), null));
        var order = supplierOrderService.createOrder(new SupplierOrderCreateRequestDto(
                supplier.supplierId(),
                List.of(new SupplierOrderLineRequestDto(product.productId(), 50))));
        supplierOrderService.updateOrder(order.orderId(),
                new SupplierOrderUpdateRequestDto("Cancelado", null));

        mockMvc.perform(post("/api/supplier-orders/" + order.orderId() + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/supplier-orders/" + order.orderId() + "/undo-receipt")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isConflict());
        assertStock(product.productId(), 20, 0);
    }

    private com.campusdual.cd2026mnd1g1.api.dto.SupplierDto createSupplier(String name) {
        return supplierService.createSupplier(
                new SupplierUpsertRequestDto(name, null, null, null, true));
    }

    private StockProductDto createProduct() {
        return createProduct("Supplier integration product " + UUID.randomUUID());
    }

    private StockProductDto createProduct(String name) {
        return createProduct(name, 0, 0);
    }

    private StockProductDto createProduct(String name, int initialUnits, int minimumStock) {
        String key = UUID.randomUUID().toString();
        return stockService.createProduct(new StockCreateRequestDto(
                name,
                "CONSUMABLE",
                initialUnits,
                minimumStock,
                "Test product",
                null,
                Set.of(),
                key), "admin");
    }

    private void assertStock(Long productId, int expectedStock, int expectedPending) {
        assertThat(stockService.findStock().products())
                .filteredOn(row -> row.productId().equals(productId))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.uds()).isEqualTo(expectedStock);
                    assertThat(row.warehouseUnits()).isEqualTo(expectedStock);
                    assertThat(row.pendingOrderUnits()).isEqualTo(expectedPending);
                });
    }

    private String adminAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "admin:admin1234".getBytes(StandardCharsets.UTF_8));
    }

    private String workerAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "Laura Méndez:worker1234".getBytes(StandardCharsets.UTF_8));
    }
}
