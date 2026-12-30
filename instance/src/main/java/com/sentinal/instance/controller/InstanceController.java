package com.sentinal.instance.controller;

import com.sentinal.instance.dto.IamRoleRequest;
import com.sentinal.instance.dto.MonitoringConfigRequest;
import com.sentinal.instance.dto.RemediationConfigRequest;
import com.sentinal.instance.dto.RemediationConfigResponse;
import com.sentinal.instance.dto.RemediationContextResponse;
import com.sentinal.instance.dto.Request;
import com.sentinal.instance.dto.Response;
import com.sentinal.instance.service.InstanceRemediationService;
import com.sentinal.instance.service.InstanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/instances")
public class InstanceController
{
    private final InstanceService instanceService;
    private final InstanceRemediationService instanceRemediationService;

    public InstanceController(
            InstanceService instanceService,
            InstanceRemediationService instanceRemediationService
    ) {
        this.instanceService = instanceService;
        this.instanceRemediationService = instanceRemediationService;
    }

    @GetMapping("/test")
    public Map<String, Object> test(Principal principal)
    {
        return  Map.of(
                "service", "instance-service",
                "message", "Protected instance endpoint reached",
                "user", principal != null ? principal.getName() : "forwarded-by-gateway"
        );
    }

    @PostMapping("/demo")
    public Response provisionDemo(@AuthenticationPrincipal Jwt jwt)
    {
        return instanceService.provisionDemoInstance(currentUserId(jwt));
    }

    @PostMapping
    public Response register(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Request request)
    {
        return instanceService.registerInstance(currentUserId(jwt), request);
    }

    @GetMapping
    public List<Response> list(@AuthenticationPrincipal Jwt jwt) {
        return instanceService.listInstances(currentUserId(jwt));
    }

    @PostMapping("/{id}/iam/setup-started")
    public ResponseEntity<Response> startIamSetup(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt)
    {
        return ResponseEntity.ok(instanceService.startIamSetup(id, currentUserId(jwt)));
    }

    @PostMapping("/{id}/iam/role")
    public ResponseEntity<Response> saveIamRole(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody IamRoleRequest request)
    {
        return ResponseEntity.ok(instanceService.saveIamRole(id, currentUserId(jwt), request));
    }

    @PostMapping("/{id}/monitoring/config")
    public ResponseEntity<Response> saveMonitoringConfig(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MonitoringConfigRequest request)
    {
        return ResponseEntity.ok(instanceService.saveMonitoringConfig(id, currentUserId(jwt), request));
    }

    @GetMapping("/{id}/onboarding")
    public ResponseEntity<Response> getOnboarding(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt)
    {
        return ResponseEntity.ok(instanceService.getOnboarding(id, currentUserId(jwt)));
    }

    @PostMapping("/{id}/iam/verify")
    public ResponseEntity<Response> verifyIamRole(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt)
    {
        return ResponseEntity.ok(instanceService.verifyIamRole(id, currentUserId(jwt)));
    }

    @PostMapping("/{id}/monitoring/verify")
    public ResponseEntity<Response> verifyMonitoring(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt)
    {
        return ResponseEntity.ok(instanceService.verifyMonitoring(id, currentUserId(jwt)));
    }

    @GetMapping("/internal/ready-for-monitoring")
    public List<Response> listReadyForMonitoring()
    {
        return instanceService.listReadyForMonitoring();
    }

    @GetMapping("/internal/{id}/monitoring-context")
    public Response getInternalMonitoringContext(@PathVariable Long id)
    {
        return instanceService.getMonitoringContext(id);
    }

    @PutMapping("/{id}/remediation/config")
    public RemediationConfigResponse configureRemediation(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RemediationConfigRequest request
    ) {
        return instanceRemediationService.configure(id, currentUserId(jwt), request);
    }

    @GetMapping("/{id}/remediation/config")
    public RemediationConfigResponse getRemediationConfiguration(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return instanceRemediationService.getConfiguration(id, currentUserId(jwt));
    }

    @PostMapping("/{id}/remediation/ssm/verify")
    public RemediationConfigResponse verifySsm(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return instanceRemediationService.verifySsm(id, currentUserId(jwt));
    }

    @GetMapping("/internal/{id}/remediation-context")
    public RemediationContextResponse getInternalRemediationContext(@PathVariable Long id) {
        return instanceRemediationService.getInternalContext(id);
    }

    private Long currentUserId(Jwt jwt)
    {
        if (jwt == null)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }

        Number userIdClaim = jwt.getClaim("userId");
        if (userIdClaim == null)
        {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token does not contain userId");
        }

        return userIdClaim.longValue();
    }

}
