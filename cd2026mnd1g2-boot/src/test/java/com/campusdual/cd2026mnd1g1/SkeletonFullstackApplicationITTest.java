package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.model.entity.RequestCategoryEntity;
import com.campusdual.cd2026mnd1g1.model.entity.RequestSubcategoryEntity;
import com.campusdual.cd2026mnd1g1.model.repository.RequestCategoryRepository;
import com.campusdual.cd2026mnd1g1.model.repository.RequestSubcategoryRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class MainApplicationITTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RequestCategoryRepository categoryRepository;

    @Autowired
    private RequestSubcategoryRepository subcategoryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void shouldLoadSpringContextAndMainBeans() {
        assertThat(applicationContext).isNotNull();
        assertThat(applicationContext.getBean("securityConfig")).isNotNull();
        assertThat(applicationContext.getBean("userController")).isNotNull();
    }


    @Test
    void shouldRequireAuthenticationForProtectedEndpoints() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void shouldPersistAndReturnSpanishTextAsUtf8() throws Exception {
        RequestCategoryEntity bedding = categoryRepository.findByActiveTrueAndTypeOrderByCategoryId("SERVICE")
                .stream()
                .filter(category -> "Ropa de cama".equals(category.getName()))
                .findFirst()
                .orElseThrow();
        RequestSubcategoryEntity subcategory = subcategoryRepository
                .findByCategoryCategoryIdAndActiveTrueOrderBySubcategoryId(bedding.getCategoryId())
                .getFirst();
        String text = "Habitación Ñandú: información, sábanas y lavandería";
        jdbcTemplate.update("UPDATE request_subcategories SET name = ?, description = ? WHERE subcategory_id = ?",
                text, text, subcategory.getSubcategoryId());
        entityManager.clear();

        String authorization = "Basic " + Base64.getEncoder().encodeToString(
                "admin:admin1234".getBytes(StandardCharsets.UTF_8));
        String response = mockMvc.perform(get("/api/categories")
                        .queryParam("type", "SERVICE")
                        .header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(response).contains(text);
        assertThat(response).contains("Cambio de sábanas.");
        assertThat(response).doesNotContain("Ã", "Â", "â", "ð", "�");
    }
}