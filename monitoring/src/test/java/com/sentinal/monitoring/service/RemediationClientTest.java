package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.ServiceFailureEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RemediationClientTest {

    private MockRestServiceServer server;
    private RemediationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RemediationClient(builder.build());
        ReflectionTestUtils.setField(client, "remediationServiceUrl", "http://remediation-service");
        ReflectionTestUtils.setField(client, "internalApiToken", "test-internal-token");
    }

    @Test
    void reusesExistingTaskWhenEventKeyConflicts() {
        ServiceFailureEvent event = new ServiceFailureEvent(
                "service-health:1:nginx:abc",
                1L,
                "i-123",
                7L,
                "nginx",
                3,
                LocalDateTime.of(2026, 8, 12, 10, 30)
        );

        server.expect(requestTo("http://remediation-service/api/remediations/internal/tasks"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Token", "test-internal-token"))
                .andExpect(jsonPath("$.eventKey").value("service-health:1:nginx:abc"))
                .andExpect(jsonPath("$.detectedAt").exists())
                .andExpect(jsonPath("$.incidentId").value(24))
                .andExpect(jsonPath("$.beforeEvidence").value("cpu=80.0"))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        server.expect(requestTo("http://remediation-service/api/remediations/internal/tasks/by-event-key?eventKey=service-health%3A1%3Anginx%3Aabc"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Internal-Token", "test-internal-token"))
                .andRespond(withSuccess("{\"id\":42,\"eventKey\":\"service-health:1:nginx:abc\",\"status\":\"WAITING_APPROVAL\"}", MediaType.APPLICATION_JSON));

        RemediationClient.DispatchResult result = client.createServiceRecoveryTask(event, 24L, "cpu=80.0");

        assertThat(result.remediationTaskId()).isEqualTo(42L);
        assertThat(result.alreadyExists()).isTrue();
        server.verify();
    }
}
