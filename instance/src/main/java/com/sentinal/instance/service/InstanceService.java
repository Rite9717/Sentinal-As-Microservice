package com.sentinal.instance.service;

import com.sentinal.instance.dto.IamRoleRequest;
import com.sentinal.instance.dto.MonitoringConfigRequest;
import com.sentinal.instance.dto.Request;
import com.sentinal.instance.dto.Response;
import com.sentinal.instance.model.InstanceEntity;
import com.sentinal.instance.repository.InstanceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class InstanceService
{
    public static final String DEMO_INSTANCE_ID = "i-demo-interview";
    public static final String DEMO_SERVICE_NAME = "nginx";

    private final InstanceRepository instanceRepository;
    private final AwsStsService awsStsService;
    private final MonitoringVerificationService monitoringVerificationService;
    private final InstanceRemediationService instanceRemediationService;

    InstanceService(
            InstanceRepository instanceRepository,
            AwsStsService awsStsService,
            MonitoringVerificationService monitoringVerificationService,
            InstanceRemediationService instanceRemediationService
    )
    {
        this.instanceRepository = instanceRepository;
        this.awsStsService = awsStsService;
        this.monitoringVerificationService = monitoringVerificationService;
        this.instanceRemediationService = instanceRemediationService;
    }

    public Response provisionDemoInstance(Long ownerUserId)
    {
        InstanceEntity instance = instanceRepository
                .findByInstanceIdAndOwnerUserId(DEMO_INSTANCE_ID, ownerUserId)
                .orElseGet(() -> createDemoInstance(ownerUserId));
        instanceRemediationService.provisionInterviewDemoPolicy(instance);
        return toResponse(instance);
    }

    public Response registerInstance(Long ownerUserId, Request request)
    {
        boolean exists = instanceRepository.existsByInstanceIdAndOwnerUserId(request.getInstanceId(), ownerUserId);
        if (exists)
        {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Instance already exists");
        }
        InstanceEntity instance = new InstanceEntity();
        instance.setInstanceId(request.getInstanceId());
        instance.setOwnerUserId(ownerUserId);
        instance.setAwsAccountId(request.getAwsAccountId());
        instance.setRegion(request.getRegion());
        instance.setName(request.getName());
        instance.setState("REGISTERED");
        instance.setOnboardingState("REGISTERED");
        instance.setCreatedAt(LocalDateTime.now());
        instance.setUpdatedAt(LocalDateTime.now());

        instance = instanceRepository.save(instance);
        return toResponse(instance);
    }

    public List<Response> listInstances(Long ownerUserId)
    {
        return instanceRepository.findByOwnerUserIdOrderByCreatedAtDesc(ownerUserId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public Response startIamSetup(Long instanceId, Long ownerId)
    {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerId);
        instance.setOnboardingState("IAM_SETUP_PENDING");
        instance.setUpdatedAt(LocalDateTime.now());
        return toResponse(instanceRepository.save(instance));
    }

    public Response saveIamRole(Long instanceId, Long ownerId, IamRoleRequest request) {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerId);

        if (!List.of("REGISTERED", "IAM_SETUP_PENDING", "IAM_ROLE_SUBMITTED").contains(instance.getOnboardingState())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "IAM setup has already been completed");
        }

        instance.setRoleArn(request.getRoleArn());
        instance.setExternalId(request.getExternalId());
        instance.setOnboardingState("IAM_ROLE_SUBMITTED");
        instance.setUpdatedAt(LocalDateTime.now());

        return toResponse(instanceRepository.save(instance));
    }

    public Response verifyIamRole(Long instanceId, Long ownerId)
    {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerId);
        if(instance.getRoleArn()== null || instance.getRoleArn().isBlank())
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "IAM role ARN is required before verification");
        }

        if (!isInterviewDemo(instance)) {
            try {
                awsStsService.verifyAssumeRole(instance.getRoleArn(), instance.getExternalId());
            } catch (Exception e) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,"Unable to assume IAM role: " + e.getMessage()
                );
            }
        }

        instance.setOnboardingState("IAM_ROLE_VERIFIED");
        instance.setUpdatedAt(LocalDateTime.now());
        return toResponse(instanceRepository.save(instance));
    }

    public Response saveMonitoringConfig(Long instanceId, Long ownerId, MonitoringConfigRequest request)
    {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerId);
        if (!"IAM_ROLE_VERIFIED".equals(instance.getOnboardingState())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "IAM role must be verified before configuring monitoring"
            );
        }
        instance.setPrometheusUrl(request.getPrometheusUrl());
        instance.setGrafanaUrl(request.getGrafanaUrl());
        instance.setNodeExporterStatus(request.getNodeExporterStatus());
        instance.setOnboardingState("MONITORING_SUBMITTED");
        instance.setUpdatedAt(LocalDateTime.now());

        return toResponse(instanceRepository.save(instance));
    }

    public Response verifyMonitoring(Long instanceId, Long ownerId) {
        InstanceEntity instance = findOwnedInstance(instanceId, ownerId);

        if (!"MONITORING_SUBMITTED".equals(instance.getOnboardingState())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Monitoring config must be submitted before verification"
            );
        }

        if (!isInterviewDemo(instance)) {
            monitoringVerificationService.verifyMonitoringStack(
                    instance.getPrometheusUrl(),
                    instance.getGrafanaUrl()
            );
        }

        instance.setNodeExporterStatus("VERIFIED");
        instance.setOnboardingState("READY_FOR_MONITORING");
        instance.setState("UP");
        instance.setUpdatedAt(LocalDateTime.now());
        instance = instanceRepository.save(instance);
        if (isInterviewDemo(instance)) {
            instanceRemediationService.provisionInterviewDemoPolicy(instance);
        }
        return toResponse(instance);
    }

    public Response getOnboarding(Long instanceId, Long ownerId)
    {
        return toResponse(findOwnedInstance(instanceId, ownerId));
    }

    public static boolean isInterviewDemo(InstanceEntity instance) {
        return instance != null && isInterviewDemoId(instance.getInstanceId());
    }

    public static boolean isInterviewDemoId(String instanceId) {
        return instanceId != null
                && (instanceId.startsWith("i-demo") || instanceId.startsWith("i-0d0"));
    }

    private InstanceEntity createDemoInstance(Long ownerUserId)
    {
        LocalDateTime now = LocalDateTime.now();
        InstanceEntity instance = new InstanceEntity();
        instance.setInstanceId(DEMO_INSTANCE_ID);
        instance.setOwnerUserId(ownerUserId);
        instance.setAwsAccountId("123456789012");
        instance.setRegion("us-east-1");
        instance.setName("Interview demo · nginx");
        instance.setState("UP");
        instance.setOnboardingState("READY_FOR_MONITORING");
        instance.setRoleArn("arn:aws:iam::123456789012:role/SentinalInterviewDemo");
        instance.setExternalId("sentinal-interview-demo");
        instance.setPrometheusUrl("http://demo.invalid/prometheus");
        instance.setGrafanaUrl("http://demo.invalid/grafana");
        instance.setNodeExporterStatus("VERIFIED");
        instance.setCreatedAt(now);
        instance.setUpdatedAt(now);
        return instanceRepository.save(instance);
    }

    private InstanceEntity findOwnedInstance(Long instanceId, Long ownerId)
    {
        return instanceRepository
                .findByIdAndOwnerUserId(instanceId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Instance not found"));
    }

    public List<Response> listReadyForMonitoring() {
        return instanceRepository.findByOnboardingStateOrderByCreatedAtDesc("READY_FOR_MONITORING")
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public Response getMonitoringContext(Long instanceId)
    {
        InstanceEntity instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Instance not found"));
        return toResponse(instance);
    }

    private Response toResponse(InstanceEntity instance)
    {
        Response response = new Response();
        response.setId(instance.getId());
        response.setOwnerUserId(instance.getOwnerUserId());
        response.setAwsAccountId(instance.getAwsAccountId());
        response.setInstanceId(instance.getInstanceId());
        response.setRegion(instance.getRegion());
        response.setName(instance.getName());
        response.setState(instance.getState());
        response.setCreatedAt(instance.getCreatedAt());
        response.setOnboardingState(instance.getOnboardingState());
        response.setRoleArn(instance.getRoleArn());
        response.setExternalId(instance.getExternalId());
        response.setPrometheusUrl(instance.getPrometheusUrl());
        response.setGrafanaUrl(instance.getGrafanaUrl());
        response.setNodeExporterStatus(instance.getNodeExporterStatus());
        return response;
    }
}
