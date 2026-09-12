package com.sentinal.incident.controller;

import com.sentinal.incident.dto.CreateIncidentRequest;
import com.sentinal.incident.repository.IncidentRepository;
import com.sentinal.incident.service.IncidentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OperatorIncidentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private IncidentRepository incidentRepository;

    @BeforeEach
    void cleanDatabase() {
        incidentRepository.deleteAll();
    }

    @Test
    void requiresJwtForOperatorEndpoints() throws Exception {
        mockMvc.perform(get("/api/incidents"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listsOnlyOwnedIncidents() throws Exception {
        createIncident("owner-event", 99L);
        createIncident("other-event", 100L);

        mockMvc.perform(get("/api/incidents")
                        .with(jwt().jwt(token -> token.subject("operator@example.com").claim("userId", 99L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].eventKey").value("owner-event"));
    }

    @Test
    void hidesAnotherOwnersIncident() throws Exception {
        Long incidentId = createIncident("private-event", 100L);

        mockMvc.perform(get("/api/incidents/{incidentId}", incidentId)
                        .with(jwt().jwt(token -> token.subject("operator@example.com").claim("userId", 99L))))
                .andExpect(status().isNotFound());
    }

    private Long createIncident(String eventKey, Long ownerUserId) {
        return incidentService.create(new CreateIncidentRequest(
                eventKey,
                1L,
                ownerUserId,
                "nginx",
                "SERVICE_UNHEALTHY",
                "nginx failed 3 consecutive Prometheus health checks",
                LocalDateTime.of(2026, 8, 12, 10, 30),
                "cpu=81.0 memory=72.0"
        )).incident().id();
    }
}
