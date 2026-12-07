package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.dto.CabinUpsertDto;
import com.campusdual.cd2026mnd1g1.api.service.CabinService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.campusdual.cd2026mnd1g1.model.entity.RequestCategoryEntity;
import com.campusdual.cd2026mnd1g1.model.entity.RequestSubcategoryEntity;
import com.campusdual.cd2026mnd1g1.model.repository.RequestCategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RequestSubcategoryRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class CabinManagementIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CabinService cabinService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private RequestCategoryRepository categoryRepository;

    @Autowired
    private RequestSubcategoryRepository subcategoryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void shouldManageCabinWithZeroIdAndPreserveRelatedDataWhenDeactivated() throws Exception {
        int updatedCabinNumber = 900_000 + (int) (System.nanoTime() % 100_000);
        JsonNode updatedCabin = objectMapper.readTree(mockMvc.perform(put("/api/admin/cabins/0")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cabinNumber\":" + updatedCabinNumber + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(updatedCabin.path("cabinId").asLong()).isZero();
        assertThat(updatedCabin.path("cabinNumber").asInt()).isEqualTo(updatedCabinNumber);

        JsonNode stay = objectMapper.readTree(mockMvc.perform(post("/api/admin/cabins/0/stays")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        long stayId = stay.path("stayId").asLong();
        String accessToken = stay.path("accessToken").asText();
        assertThat(stay.path("cabinId").asLong()).isZero();

        RequestCategoryEntity category = categoryRepository.findByActiveTrueAndTypeOrderByCategoryId("SERVICE")
                .stream().findFirst().orElseThrow();
        RequestSubcategoryEntity subcategory = subcategoryRepository
                .findByCategoryCategoryIdAndActiveTrueOrderBySubcategoryId(category.getCategoryId())
                .getFirst();
        String requestBody = """
                {"categoryId":%d,"subcategoryId":%d,"quantity":1,
                 "preferredDelivery":"ASAP","cabinNumber":null,"description":null}
                """.formatted(category.getCategoryId(), subcategory.getSubcategoryId());
        JsonNode request = objectMapper.readTree(mockMvc.perform(post("/api/public/cabins/" + accessToken + "/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        long requestId = request.path("serviceRequestId").asLong();

        mockMvc.perform(post("/api/admin/cabins/0/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, workerAuthorization()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/cabins/0")
                        .header(HttpHeaders.AUTHORIZATION, workerAuthorization()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/cabins/0/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isNoContent());

        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cabins WHERE cabin_id = 0 AND active = FALSE", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cabin_stays WHERE stay_id = ? AND cabin_id = 0 AND access_token = ?",
                Integer.class, stayId, accessToken)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM service_requests WHERE service_request_id = ? AND cabin_id = 0 AND stay_id = ?",
                Integer.class, requestId, stayId)).isEqualTo(1);
        mockMvc.perform(get("/api/public/cabins/" + accessToken))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/admin/cabins/0/stays")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/admin/cabins/0")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/admin/cabins/0/activate")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk());
        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cabins WHERE cabin_id = 0 AND active = TRUE", Integer.class)).isEqualTo(1);
        mockMvc.perform(get("/api/public/cabins/" + accessToken))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectNegativeCabinIds() throws Exception {
        assertThatThrownBy(() -> cabinService.updateCabin(null, new CabinUpsertDto(405)))
                .isInstanceOf(IllegalArgumentException.class);
        mockMvc.perform(put("/api/admin/cabins/-1")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cabinNumber\":405}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/admin/cabins/-1")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/cabins/-1/stays")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    void shouldIssueUniqueActiveStayLinksAndIsolateRequestsBetweenStays() throws Exception {
        int cabinNumber = 900_000 + (int) (System.nanoTime() % 100_000);
        JsonNode createdCabin = objectMapper.readTree(mockMvc.perform(post("/api/admin/cabins")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cabinNumber\":" + cabinNumber + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        long cabinId = createdCabin.path("cabinId").asLong();
        assertThat(createdCabin.path("activeStayToken").isNull()).isTrue();
        String inactiveToken = "A".repeat(43);
        mockMvc.perform(get("/api/public/cabins/" + inactiveToken))
                .andExpect(status().isConflict());

        JsonNode firstStay = objectMapper.readTree(mockMvc.perform(post("/api/admin/cabins/" + cabinId + "/stays")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(firstStay.has("accessCode")).isFalse();
        String firstToken = firstStay.path("accessToken").asText();
        assertThat(firstToken).hasSizeGreaterThanOrEqualTo(40);
        mockMvc.perform(get("/api/public/cabins/" + firstToken))
                .andExpect(status().isOk());

        RequestCategoryEntity category = categoryRepository.findByActiveTrueAndTypeOrderByCategoryId("SERVICE")
                .stream().findFirst().orElseThrow();
        RequestSubcategoryEntity subcategory = subcategoryRepository
                .findByCategoryCategoryIdAndActiveTrueOrderBySubcategoryId(category.getCategoryId())
                .getFirst();
        String requestBody = """
                {"categoryId":%d,"subcategoryId":%d,"quantity":1,
                 "preferredDelivery":"ASAP","cabinNumber":null,"description":null}
                """.formatted(category.getCategoryId(), subcategory.getSubcategoryId());

        JsonNode request = objectMapper.readTree(mockMvc.perform(post("/api/public/cabins/" + firstToken + "/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        long requestId = request.path("serviceRequestId").asLong();

        String firstStayRequests = mockMvc.perform(get("/api/public/cabins/" + firstToken + "/requests"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(firstStayRequests).contains("\"serviceRequestId\":" + requestId);
        mockMvc.perform(post("/api/admin/cabins/" + cabinId + "/stays/end")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/public/cabins/" + firstToken))
                        .andExpect(status().isConflict());

        JsonNode secondStay = objectMapper.readTree(mockMvc.perform(post("/api/admin/cabins/" + cabinId + "/stays")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(secondStay.has("accessCode")).isFalse();
        String secondToken = secondStay.path("accessToken").asText();
        assertThat(secondToken).hasSizeGreaterThanOrEqualTo(40).isNotEqualTo(firstToken);

        String secondStayRequests = mockMvc.perform(get("/api/public/cabins/" + secondToken + "/requests"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(secondStayRequests).isEqualTo("[]");
        mockMvc.perform(get("/api/public/cabins/" + secondToken + "/requests/" + requestId))
                .andExpect(status().isNotFound());
        String adminCabins = mockMvc.perform(get("/api/admin/cabins")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(adminCabins).contains("\"activeStayToken\":\"" + secondToken + "\"");
        assertThat(adminCabins).doesNotContain(firstToken);
        mockMvc.perform(post("/api/admin/cabins/" + cabinId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/admin/cabins/" + cabinId)
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isConflict());
    }

    @Test
    @Transactional
    void shouldPermanentlyDeleteCabinWithoutHistoryAndAllowNumberReuse() throws Exception {
        int cabinNumber = 900_000 + (int) (System.nanoTime() % 100_000);
        JsonNode createdCabin = objectMapper.readTree(mockMvc.perform(post("/api/admin/cabins")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cabinNumber\":" + cabinNumber + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        long cabinId = createdCabin.path("cabinId").asLong();

        mockMvc.perform(delete("/api/admin/cabins/" + cabinId)
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isNoContent());
        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cabins WHERE cabin_id = ?", Integer.class, cabinId)).isZero();

        mockMvc.perform(post("/api/admin/cabins")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cabinNumber\":" + cabinNumber + "}"))
                .andExpect(status().isCreated());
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
