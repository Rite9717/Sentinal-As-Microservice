package com.sentinal.remediation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinal.remediation.dto.CreateRemediationTaskRequest;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.exception.DuplicateRemediationEventException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "sentinal.dispatch", name = "sqs-listener-enabled", havingValue = "true", matchIfMissing = false)
public class SqsDispatchListener {

    private final SqsClient sqsClient;
    private final RemediationOrchestrationService orchestrationService;
    private final RemediationTaskService taskService;
    private final IncidentClient incidentClient;
    private final ObjectMapper objectMapper;
    private final String queueUrl;

    public SqsDispatchListener(
            SqsClient sqsClient,
            RemediationOrchestrationService orchestrationService,
            RemediationTaskService taskService,
            IncidentClient incidentClient,
            ObjectMapper objectMapper,
            @Value("${sentinal.dispatch.queue-url}") String queueUrl
    ) {
        this.sqsClient = sqsClient;
        this.orchestrationService = orchestrationService;
        this.taskService = taskService;
        this.incidentClient = incidentClient;
        this.objectMapper = objectMapper;
        this.queueUrl = queueUrl;
    }

    @Scheduled(fixedDelayString = "${sentinal.dispatch.poll-delay-ms:5000}")
    public void poll() {
        if (queueUrl == null || queueUrl.isBlank()) {
            return;
        }
        sqsClient.receiveMessage(ReceiveMessageRequest.builder()
                        .queueUrl(queueUrl)
                        .maxNumberOfMessages(5)
                        .waitTimeSeconds(2)
                        .build())
                .messages()
                .forEach(this::handle);
    }

    void handle(Message message) {
        try {
            CreateRemediationTaskRequest request = objectMapper.readValue(message.body(), CreateRemediationTaskRequest.class);
            RemediationTaskResponse task;
            try {
                task = orchestrationService.createAndPlan(request);
            } catch (DuplicateRemediationEventException duplicate) {
                task = taskService.getTaskByEventKey(request.eventKey());
            }
            incidentClient.markRemediating(task.incidentId(), task.id());
            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .receiptHandle(message.receiptHandle())
                    .build());
        } catch (Exception exception) {
            log.error("SQS remediation dispatch failed and will retry or land on the DLQ: {}", exception.getMessage());
        }
    }
}
