package com.sentinal.remediation.service;

import com.sentinal.remediation.observability.CorrelationIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@Slf4j
public class RemediationStartupReconciler implements ApplicationRunner {

    private final RemediationTaskService taskService;
    private final RemediationVerificationService verificationService;

    public RemediationStartupReconciler(
            RemediationTaskService taskService,
            RemediationVerificationService verificationService
    ) {
        this.taskService = taskService;
        this.verificationService = verificationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        reconcileInFlightTasks();
    }

    public int reconcileInFlightTasks() {
        MDC.put(CorrelationIdFilter.MDC_KEY, "startup-reconcile-" + UUID.randomUUID());
        try {
            List<Long> taskIds = taskService.getVerificationCandidateIds();
            log.info("Reconciling {} in-flight remediation tasks", taskIds.size());
            int processed = 0;
            for (Long taskId : taskIds) {
                try {
                    verificationService.verify(taskId);
                    processed++;
                } catch (Exception exception) {
                    log.warn("Startup reconciliation failed for remediation task {}: {}", taskId, exception.getMessage());
                }
            }
            return processed;
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
