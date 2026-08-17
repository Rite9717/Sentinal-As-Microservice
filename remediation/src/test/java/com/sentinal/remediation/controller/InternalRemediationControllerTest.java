package com.sentinal.remediation.controller;

import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.repository.RemediationStepRepository;
import com.sentinal.remediation.repository.RemediationTaskRepository;
import com.sentinal.remediation.repository.RemediationVerificationRepository;
import com.sentinal.remediation.service.InstanceRemediationContextClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InternalRemediationControllerTest {

    private static final String INTERNAL_TOKEN = "test-internal-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RemediationStepRepository stepRepository;

    @Autowired
    private RemediationTaskRepository taskRepository;

    @Autowired
    private RemediationVerificationRepository verificationRepository;

    @MockitoBean
    private InstanceRemediationContextClient contextClient;

    @BeforeEach
    void cleanDatabase() {
        verificationRepository.deleteAll();
        stepRepository.deleteAll();
        taskRepository.deleteAll();
    }

    @Test
    void rejectsInternalRequestWithoutServiceToken() throws Exception {
        mockMvc.perform(get("/api/remediations/internal/tasks/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createsTaskWithValidServiceToken() throws Exception {
        when(contextClient.getContext(1L)).thenReturn(readyContext());

        mockMvc.perform(post("/api/remediations/internal/tasks")
                        .header("X-Internal-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventKey": "controller-event-1",
                                  "instanceId": 1,
                                  "incidentId": 24,
                                  "serviceName": "nginx",
                                  "eventType": "SERVICE_UNHEALTHY",
                                  "triggerReason": "nginx failed three consecutive health checks"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING_APPROVAL"))
                .andExpect(jsonPath("$.ownerUserId").value(7))
                .andExpect(jsonPath("$.runbookKey").value("RESTART_SYSTEMD_SERVICE"))
                .andExpect(jsonPath("$.runbookVersion").value("1"))
                .andExpect(jsonPath("$.risk").value("MEDIUM"))
                .andExpect(jsonPath("$.approvalRequired").value(true))
                .andExpect(jsonPath("$.steps.length()").value(3));
    }

    @Test
    void rejectsServiceThatIsNotAllowlisted() throws Exception {
        when(contextClient.getContext(1L)).thenReturn(readyContext());

        mockMvc.perform(post("/api/remediations/internal/tasks")
                        .header("X-Internal-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventKey": "controller-event-blocked",
                                  "instanceId": 1,
                                  "serviceName": "sshd",
                                  "eventType": "SERVICE_UNHEALTHY",
                                  "triggerReason": "sshd failed three consecutive health checks"
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Service sshd is not allowlisted for this instance"));
    }

    private InstanceRemediationContextDto readyContext() {
        return new InstanceRemediationContextDto(
                1L,
                "i-1234567890abcdef0",
                7L,
                "123456789012",
                "us-east-1",
                "arn:aws:iam::123456789012:role/SentinalRemediationRole",
                "external-id",
                "UP",
                "READY_FOR_MONITORING",
                "http://prometheus:9090",
                "CONNECTED",
                null,
                true,
                "MANUAL_APPROVAL",
                List.of("nginx"),
                true,
                List.of()
        );
    }
}
