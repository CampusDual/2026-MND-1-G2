package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import com.campusdual.cd2026mnd1g1.model.entity.ServiceRequestEntity;
import com.campusdual.cd2026mnd1g1.model.repository.CabinRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RequestCategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RequestSubcategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.ServiceRequestRepository;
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
import java.time.LocalDateTime;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RequestIncidentIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CabinRepository cabinRepository;

    @Autowired
    private RequestCategoryRepository categoryRepository;

    @Autowired
    private RequestSubcategoryRepository subcategoryRepository;

    @Autowired
    private ServiceRequestRepository requestRepository;

    @Autowired
    private RequestService requestService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void administratorCanCreateAnIncidentUsingTheExistingEndpoint() throws Exception {
        var category = categoryRepository.findByActiveTrueAndTypeOrderByCategoryId("INCIDENT")
                .stream().findFirst().orElseThrow();
        var subcategory = subcategoryRepository
                .findByCategoryCategoryIdAndActiveTrueOrderBySubcategoryId(category.getCategoryId())
                .getFirst();
        var cabin = cabinRepository.findAll().stream()
                .filter(row -> Boolean.TRUE.equals(row.getActive()))
                .findFirst().orElseThrow();
        String requestBody = """
                {"categoryId":%d,"subcategoryId":%d,"quantity":null,
                 "preferredDelivery":null,"cabinNumber":%d,"description":"Incidencia administrativa"}
                """.formatted(category.getCategoryId(), subcategory.getSubcategoryId(), cabin.getCabinNumber());

        String response = mockMvc.perform(post("/api/incidents")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(response).contains("\"status\":\"PENDING\"");
        assertThat(requestRepository.findAll()).anySatisfy(request -> {
            assertThat(request.getDescription()).isEqualTo("Incidencia administrativa");
            assertThat(request.getCategory().getType()).isEqualTo("INCIDENT");
        });
    }

    @Test
    void inactiveOtherProblemCategoryIsHiddenForCreationButHistoricalRequestsRemainReadable() throws Exception {
        var category = categoryRepository.findAll().stream()
                .filter(row -> "INCIDENT".equals(row.getType()))
                .filter(row -> "Otro problema".equals(row.getName()))
                .findFirst().orElseThrow();
        jdbcTemplate.update("""
                INSERT INTO request_subcategories (category_id, name, description, icon, active)
                VALUES (?, 'Incidencia histórica', 'Incidencia histórica', 'other', TRUE)
                """, category.getCategoryId());
        var subcategory = subcategoryRepository
                .findByCategoryCategoryIdAndActiveTrueOrderBySubcategoryId(category.getCategoryId())
                .getFirst();
        var cabin = cabinRepository.findAll().stream()
                .filter(row -> Boolean.TRUE.equals(row.getActive()))
                .findFirst().orElseThrow();

        assertThat(category.getActive()).isFalse();
        assertThat(requestService.findCategories("INCIDENT"))
                .noneMatch(item -> item.categoryId().equals(category.getCategoryId()));

        String requestBody = """
                {"categoryId":%d,"subcategoryId":%d,"quantity":null,
                 "preferredDelivery":null,"cabinNumber":%d,"description":"No crear categoría retirada"}
                """.formatted(category.getCategoryId(), subcategory.getSubcategoryId(), cabin.getCabinNumber());
        mockMvc.perform(post("/api/incidents")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict());

        ServiceRequestEntity historicalRequest = new ServiceRequestEntity();
        LocalDateTime now = LocalDateTime.now();
        historicalRequest.setCabin(cabin);
        historicalRequest.setCategory(category);
        historicalRequest.setSubcategory(subcategory);
        historicalRequest.setStatus("RESOLVED");
        historicalRequest.setCreatedAt(now);
        historicalRequest.setUpdatedAt(now);
        historicalRequest = requestRepository.saveAndFlush(historicalRequest);

        mockMvc.perform(get("/api/requests/" + historicalRequest.getServiceRequestId())
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Otro problema"));
    }

    private String adminAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "admin:admin1234".getBytes(StandardCharsets.UTF_8));
    }
}
