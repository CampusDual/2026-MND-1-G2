package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.dto.ProductSupplierLinkRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.StockCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierAccountRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderCreateRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierOrderLineRequestDto;
import com.campusdual.cd2026mnd1g1.api.dto.SupplierUpsertRequestDto;
import com.campusdual.cd2026mnd1g1.api.service.StockService;
import com.campusdual.cd2026mnd1g1.api.service.SupplierOrderService;
import com.campusdual.cd2026mnd1g1.api.service.SupplierService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SupplierOrdersIT {
    @Autowired
    private SupplierService supplierService;

    @Autowired
    private SupplierOrderService supplierOrderService;

    @Autowired
    private StockService stockService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void providerCanUpdateItsPersistedOrderUsingThePositiveDatabaseId() throws Exception {
        var supplier = supplierService.createSupplier(
                new SupplierUpsertRequestDto("Proveedor órdenes " + UUID.randomUUID(), null, null, null, true));
        var product = stockService.createProduct(new StockCreateRequestDto(
                "Producto pedido " + UUID.randomUUID(),
                "CONSUMABLE",
                0,
                5,
                "Prueba de pedido",
                null,
                Set.of(),
                UUID.randomUUID().toString()), "admin");
        supplierService.linkSupplier(product.productId(),
                new ProductSupplierLinkRequestDto(supplier.supplierId(), BigDecimal.ONE, null));

        var order = supplierOrderService.createOrder(new SupplierOrderCreateRequestDto(
                supplier.supplierId(),
                java.util.List.of(new SupplierOrderLineRequestDto(product.productId(), 12))));
        assertThat(order.orderId()).isPositive();
        assertThat(order.status()).isEqualTo("Pendiente");

        String username = "provider-" + UUID.randomUUID();
        supplierOrderService.provisionSupplierAccount(supplier.supplierId(),
                new SupplierAccountRequestDto(username, "securePass123"));
        LocalDate deliveryDate = LocalDate.now().plusDays(5);

        mockMvc.perform(patch("/api/provider/orders/" + order.orderId())
                        .header(HttpHeaders.AUTHORIZATION, basicAuthorization(username, "securePass123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"Aceptado","deliveryDate":"%s"}
                                """.formatted(deliveryDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(order.orderId()))
                .andExpect(jsonPath("$.status").value("Aceptado"))
                .andExpect(jsonPath("$.deliveryDate").value(deliveryDate.toString()));

        assertThat(supplierOrderService.findAllOrders())
                .filteredOn(existing -> existing.orderId().equals(order.orderId()))
                .singleElement()
                .satisfies(updated -> {
                    assertThat(updated.status()).isEqualTo("Aceptado");
                    assertThat(updated.deliveryDate()).isEqualTo(deliveryDate);
                });
    }

    private String basicAuthorization(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
