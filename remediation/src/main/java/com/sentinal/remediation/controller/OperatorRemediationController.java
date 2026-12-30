package com.sentinal.remediation.controller;

import com.sentinal.remediation.dto.OperatorDecisionRequest;
import com.sentinal.remediation.dto.RemediationTaskResponse;
import com.sentinal.remediation.dto.RemediationVerificationResponse;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.service.OperatorRemediationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/remediations/tasks")
public class OperatorRemediationController {

    private final OperatorRemediationService remediationService;

    public OperatorRemediationController(OperatorRemediationService remediationService) {
        this.remediationService = remediationService;
    }

    @GetMapping
    public List<RemediationTaskResponse> listTasks(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) RemediationStatus status
    ) {
        return remediationService.list(currentUserId(jwt), status);
    }

    @GetMapping("/{taskId}")
    public RemediationTaskResponse getTask(
            @PathVariable Long taskId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return remediationService.get(taskId, currentUserId(jwt));
    }

    @GetMapping("/{taskId}/verification")
    public RemediationVerificationResponse getVerification(
            @PathVariable Long taskId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return remediationService.getVerification(taskId, currentUserId(jwt));
    }

    @PostMapping("/{taskId}/approve")
    public RemediationTaskResponse approveAndExecute(
            @PathVariable Long taskId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody OperatorDecisionRequest request
    ) {
        Long userId = currentUserId(jwt);
        return remediationService.approveAndExecute(
                taskId,
                userId,
                operatorIdentity(jwt, userId),
                request.message()
        );
    }

    @PostMapping("/{taskId}/reject")
    public RemediationTaskResponse reject(
            @PathVariable Long taskId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody OperatorDecisionRequest request
    ) {
        Long userId = currentUserId(jwt);
        return remediationService.reject(
                taskId,
                userId,
                operatorIdentity(jwt, userId),
                request.message()
        );
    }

    @PostMapping("/{taskId}/cancel")
    public RemediationTaskResponse cancel(
            @PathVariable Long taskId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody OperatorDecisionRequest request
    ) {
        Long userId = currentUserId(jwt);
        return remediationService.cancel(
                taskId,
                userId,
                operatorIdentity(jwt, userId),
                request.message()
        );
    }

    @PostMapping("/{taskId}/diagnose")
    public RemediationTaskResponse diagnose(
            @PathVariable Long taskId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return remediationService.diagnose(taskId, currentUserId(jwt));
    }

    private Long currentUserId(Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        Number userId = jwt.getClaim("userId");
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token does not contain userId");
        }
        return userId.longValue();
    }

    private String operatorIdentity(Jwt jwt, Long userId) {
        String subject = jwt.getSubject();
        return subject == null || subject.isBlank() ? "user:" + userId : subject;
    }
}
