package com.sentinal.monitoring.service;

import com.sentinal.monitoring.dto.ServiceFailureEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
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
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class IncidentClientTest {

    private MockRestServiceServer server;
    private IncidentClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new IncidentClient(builder.build());
        ReflectionTestUtils.setField(client, "incidentServiceUrl", "http://incident-service");
        ReflectionTestUtils.setField(client, "internalApiToken", "test-internal-token");
    }

    @Test
    void createsIncidentThenMarksItRemediating() {
        ServiceFailureEvent event = new ServiceFailureEvent(
                "service-health:1:nginx:abc",
                1L,
                "i-123",
                7L,
                "nginx",
                3,
                LocalDateTime.of(2026, 8, 12, 10, 30)
        );

        server.expect(requestTo("http://incident-service/api/incidents/internal"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Token", "test-internal-token"))
                .andExpect(jsonPath("$.eventKey").value("service-health:1:nginx:abc"))
                .andExpect(jsonPath("$.ownerUserId").value(7))
                .andExpect(jsonPath("$.evidenceSnapshot").value("cpu=80.0"))
                .andRespond(withSuccess("{\"id\":11,\"eventKey\":\"service-health:1:nginx:abc\",\"status\":\"OPEN\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://incident-service/api/incidents/internal/11"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.remediationTaskId").value(42))
                .andRespond(withSuccess("{\"id\":11,\"status\":\"REMEDIATING\"}", MediaType.APPLICATION_JSON));

        Long incidentId = client.createServiceIncident(event, "cpu=80.0");
        client.markRemediating(incidentId, 42L);

        assertThat(incidentId).isEqualTo(11L);
        server.verify();
    }
}
