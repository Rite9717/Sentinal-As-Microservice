package com.sentinal.remediation.service;

import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.InstanceRemediationContextDto;
import com.sentinal.remediation.exception.RemediationPolicyViolationException;
import com.sentinal.remediation.model.RemediationEventType;
import com.sentinal.remediation.model.RemediationRisk;
import com.sentinal.remediation.model.RunbookKey;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RemediationPolicyServiceTest {

    private final RemediationPolicyService policyService =
            new RemediationPolicyService(new RunbookRegistry());

    @Test
    void selectsVersionedManualApprovalRunbook() {
        RemediationPlan plan = policyService.plan(request("nginx"), context(true, List.of("nginx")));

        assertThat(plan.runbookKey()).isEqualTo(RunbookKey.RESTART_SYSTEMD_SERVICE);
        assertThat(plan.runbookVersion()).isEqualTo("1");
        assertThat(plan.risk()).isEqualTo(RemediationRisk.MEDIUM);
        assertThat(plan.approvalRequired()).isTrue();
    }

    @Test
    void rejectsInstanceThatIsNotReady() {
        assertThatThrownBy(() -> policyService.plan(request("nginx"), context(false, List.of("nginx"))))
                .isInstanceOf(RemediationPolicyViolationException.class)
                .hasMessageContaining("not ready for remediation");
    }

    @Test
    void rejectsNonAllowlistedService() {
        assertThatThrownBy(() -> policyService.plan(request("sshd"), context(true, List.of("nginx"))))
                .isInstanceOf(RemediationPolicyViolationException.class)
                .hasMessageContaining("not allowlisted");
    }

    private CreateRemediationTaskRequest request(String serviceName) {
        return new CreateRemediationTaskRequest(
                "event-key",
                1L,
                null,
                serviceName,
                RemediationEventType.SERVICE_UNHEALTHY,
                serviceName + " failed health checks",
                null,
                null
        );
    }

    private InstanceRemediationContextDto context(boolean ready, List<String> services) {
        return new InstanceRemediationContextDto(
                1L,
                "i-1234567890abcdef0",
                99L,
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
                services,
                ready,
                ready ? List.of() : List.of("SSM connectivity is not verified")
        );
    }
}
