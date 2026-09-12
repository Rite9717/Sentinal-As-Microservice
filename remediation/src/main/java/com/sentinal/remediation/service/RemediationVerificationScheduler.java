package com.sentinal.remediation.service;

import com.sentinal.remediation.observability.CorrelationIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
@ConditionalOnProperty(
        prefix = "sentinal.verification",
        name = "scheduler-enabled",
        havingValue = "true",
        matchIfMissing = false
)
public class RemediationVerificationScheduler {

    private final RemediationTaskService taskService;
    private final RemediationVerificationService verificationService;

    public RemediationVerificationScheduler(
            RemediationTaskService taskService,
            RemediationVerificationService verificationService
    ) {
        this.taskService = taskService;
        this.verificationService = verificationService;
    }

    @Scheduled(fixedDelayString = "${sentinal.verification.scheduler-delay-ms:5000}")
    public void verifyActiveTasks() {
        MDC.put(CorrelationIdFilter.MDC_KEY, "verification-" + UUID.randomUUID());
        try {
            for (Long taskId : taskService.getVerificationCandidateIds()) {
                try {
                    verificationService.verify(taskId);
                } catch (Exception exception) {
                    log.warn("Verification attempt failed for remediation task {}: {}", taskId, exception.getMessage());
                }
            }
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
