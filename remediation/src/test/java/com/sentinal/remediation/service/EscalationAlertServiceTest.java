package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.DiagnosticReportDto;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EscalationAlertServiceTest {

    @Test
    void postsStructuredEscalationPayloadWithDiagnosis() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://hooks.example.test/sentinal"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.event").value("REMEDIATION_ESCALATED"))
                .andExpect(jsonPath("$.taskId").value(42))
                .andExpect(jsonPath("$.serviceName").value("nginx"))
                .andExpect(jsonPath("$.cascadingRiskLevel").value("CATASTROPHIC"))
                .andExpect(jsonPath("$.probableRootCause").value("Invalid service configuration"))
                .andRespond(withSuccess());

        EscalationAlertService alertService = new EscalationAlertService(
                builder.build(),
                "https://hooks.example.test/sentinal"
        );

        alertService.notifyEscalated(sampleEscalatedTask());
        server.verify();
    }

    @Test
    void swallowsWebhookFailuresSoEscalationNeverBreaks() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://hooks.example.test/sentinal"))
                .andRespond(withServerError());

        EscalationAlertService alertService = new EscalationAlertService(
                builder.build(),
                "https://hooks.example.test/sentinal"
        );

        assertThatNoException().isThrownBy(() -> alertService.notifyEscalated(sampleEscalatedTask()));
        server.verify();
    }

    @Test
    void buildPayloadIncludesOperatorTextAndDependencies() {
        Map<String, Object> payload = EscalationAlertService.buildPayload(sampleEscalatedTask());

        assertThat(payload.get("text").toString())
                .contains("Task #42")
                .contains("nginx")
                .contains("CATASTROPHIC")
                .contains("Invalid service configuration");
        assertThat(payload.get("downstreamDependents")).isEqualTo(List.of("api-gateway.service"));
    }

    private RemediationTaskResponse sampleEscalatedTask() {
        LocalDateTime now = LocalDateTime.now();
        DiagnosticReportDto report = new DiagnosticReportDto(
                true,
                false,
                "nginx failed syntax validation in nginx.conf.",
                "Invalid service configuration",
                List.of(),
                new DiagnosticReportDto.DependencyImpactDto(
                        List.of("network.target"),
                        List.of("api-gateway.service"),
                        "CATASTROPHIC",
                        "api-gateway.service depends on nginx."
                ),
                List.of(),
                "Advisory only",
                "deterministic-diagnostics"
        );
        return new RemediationTaskResponse(
                42L, "evt-42", 1L, 9L, 7L, "nginx",
                RemediationEventType.SERVICE_UNHEALTHY,
                RunbookKey.RESTART_SYSTEMD_SERVICE,
                RemediationRisk.MEDIUM,
                RemediationStatus.ESCALATED,
                "nginx unhealthy",
                "1",
                true,
                "plan",
                "cmd-42",
                "Did not become healthy",
                now,
                "cpu=30",
                1,
                now,
                now,
                now,
                now,
                now,
                false,
                null,
                null,
                List.of(),
                report,
                now
        );
    }
}
