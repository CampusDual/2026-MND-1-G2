package com.campusdual.cd2026mnd1g1;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    private String adminAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                "admin:admin1234".getBytes(StandardCharsets.UTF_8));
    }
}
