package com.sentinal.incident.controller;

import com.sentinal.incident.repository.IncidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InternalIncidentControllerTest {

    private static final String TOKEN = "test-internal-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidentRepository incidentRepository;

    @BeforeEach
    void cleanDatabase() {
        incidentRepository.deleteAll();
    }

    @Test
    void rejectsInternalRequestWithoutServiceToken() throws Exception {
        mockMvc.perform(get("/api/incidents/internal/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createsIncidentAndReplaysTheSameEventKey() throws Exception {
        String body = """
                {
                  "eventKey": "service-health:1:nginx:abc",
                  "instanceId": 1,
                  "ownerUserId": 7,
                  "serviceName": "nginx",
                  "eventType": "SERVICE_UNHEALTHY",
                  "triggerReason": "nginx failed 3 consecutive Prometheus health checks",
                  "detectedAt": "2026-08-12T10:30:00",
                  "evidenceSnapshot": "cpu=81.0 memory=72.0 disk=41.0 service=nginx status=UNHEALTHY"
                }
                """;

        mockMvc.perform(post("/api/incidents/internal")
                        .header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.serviceName").value("nginx"))
                .andExpect(jsonPath("$.evidenceSnapshot").value("cpu=81.0 memory=72.0 disk=41.0 service=nginx status=UNHEALTHY"));

        mockMvc.perform(post("/api/incidents/internal")
                        .header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventKey").value("service-health:1:nginx:abc"));
    }

    @Test
    void linksRemediationTaskAndMarksIncidentRemediating() throws Exception {
        mockMvc.perform(post("/api/incidents/internal")
                        .header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventKey": "service-health:1:nginx:link",
                                  "instanceId": 1,
                                  "ownerUserId": 7,
                                  "serviceName": "nginx",
                                  "eventType": "SERVICE_UNHEALTHY",
                                  "triggerReason": "nginx failed 3 consecutive Prometheus health checks"
                                }
                                """))
                .andExpect(status().isCreated());

        Long incidentId = incidentRepository.findByEventKey("service-health:1:nginx:link").orElseThrow().getId();

        mockMvc.perform(put("/api/incidents/internal/{incidentId}", incidentId)
                        .header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "remediationTaskId": 42
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMEDIATING"))
                .andExpect(jsonPath("$.remediationTaskId").value(42));
    }
}
