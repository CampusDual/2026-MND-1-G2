package com.campusdual.cd2026mnd1g1;

import com.campusdual.cd2026mnd1g1.api.service.RequestService;
import com.campusdual.cd2026mnd1g1.model.exception.RequestConflictException;
import com.campusdual.cd2026mnd1g1.model.repository.UserRepository;
import com.campusdual.cd2026mnd1g1.model.repository.WorkerRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WorkerLifecycleIT {
    private static final String PASSWORD = "Lifecycle123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RequestService requestService;

    @Autowired
    private WorkerRepository workerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldDeactivateReactivateAndPermanentlyDeleteWorker() throws Exception {
        String workerName = "Lifecycle " + UUID.randomUUID();
        String username = workerName.toLowerCase().replaceAll("\\s+", ".");
        String requestBody = objectMapper.writeValueAsString(new WorkerRequest(
                workerName, PASSWORD, "HOUSEKEEPING"));

        JsonNode created = objectMapper.readTree(mockMvc.perform(post("/api/workers")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        long workerId = created.path("workerId").asLong();
        assertThat(created.path("active").asBoolean()).isTrue();
        String workerAuthorization = basicAuthorization(username, PASSWORD);

        mockMvc.perform(get("/api/stock").header(HttpHeaders.AUTHORIZATION, workerAuthorization))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/workers/" + workerId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, workerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/workers/" + workerId)
                        .header(HttpHeaders.AUTHORIZATION, workerAuthorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/workers/" + workerId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/stock").header(HttpHeaders.AUTHORIZATION, workerAuthorization))
                .andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> requestService.assign(1L, workerId))
                .isInstanceOf(RequestConflictException.class)
                .hasMessageContaining("desactivado");

        mockMvc.perform(post("/api/workers/" + workerId + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/stock").header(HttpHeaders.AUTHORIZATION, workerAuthorization))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/workers/" + workerId)
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization()))
                .andExpect(status().isNoContent());
        assertThat(workerRepository.existsById(workerId)).isFalse();
        assertThat(userRepository.existsByUsername(username)).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, username)).isZero();

        mockMvc.perform(post("/api/workers")
                        .header(HttpHeaders.AUTHORIZATION, adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());
    }

    private String adminAuthorization() {
        return basicAuthorization("admin", "admin1234");
    }

    private String basicAuthorization(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(
                credentials.getBytes(StandardCharsets.UTF_8));
    }

    private record WorkerRequest(String name, String password, String department) {
    }
}
