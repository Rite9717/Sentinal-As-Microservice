package com.sentinal.incident.service;

import com.sentinal.incident.dto.CreateIncidentRequest;
import com.sentinal.incident.dto.IncidentResponse;
import com.sentinal.incident.dto.UpdateIncidentRequest;
import com.sentinal.incident.exception.IncidentNotFoundException;
import com.sentinal.incident.model.Incident;
import com.sentinal.incident.model.IncidentStatus;
import com.sentinal.incident.repository.IncidentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;

    public IncidentService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    @Transactional
    public CreatedIncident create(CreateIncidentRequest request) {
        Incident existing = incidentRepository.findByEventKey(request.eventKey()).orElse(null);
        if (existing != null) {
            return new CreatedIncident(toResponse(existing), true);
        }

        LocalDateTime now = LocalDateTime.now();
        Incident incident = new Incident();
        incident.setEventKey(request.eventKey());
        incident.setInstanceId(request.instanceId());
        incident.setOwnerUserId(request.ownerUserId());
        incident.setServiceName(request.serviceName());
        incident.setEventType(request.eventType());
        incident.setStatus(IncidentStatus.OPEN);
        incident.setTriggerReason(request.triggerReason());
        incident.setEvidenceSnapshot(request.evidenceSnapshot());
        incident.setDetectedAt(request.detectedAt() == null ? now : request.detectedAt());
        incident.setCreatedAt(now);
        incident.setUpdatedAt(now);

        try {
            return new CreatedIncident(toResponse(incidentRepository.saveAndFlush(incident)), false);
        } catch (DataIntegrityViolationException exception) {
            Incident raced = incidentRepository.findByEventKey(request.eventKey())
                    .orElseThrow(() -> exception);
            return new CreatedIncident(toResponse(raced), true);
        }
    }

    @Transactional
    public IncidentResponse update(Long incidentId, UpdateIncidentRequest request) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IncidentNotFoundException(incidentId));
        if (request.remediationTaskId() != null) {
            incident.setRemediationTaskId(request.remediationTaskId());
            if (incident.getStatus() == IncidentStatus.OPEN) {
                incident.setStatus(IncidentStatus.REMEDIATING);
            }
        }
        if (request.status() != null) {
            incident.setStatus(request.status());
        }
        incident.setUpdatedAt(LocalDateTime.now());
        return toResponse(incidentRepository.save(incident));
    }

    @Transactional(readOnly = true)
    public IncidentResponse get(Long incidentId) {
        return toResponse(incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IncidentNotFoundException(incidentId)));
    }

    @Transactional(readOnly = true)
    public IncidentResponse getOwned(Long incidentId, Long ownerUserId) {
        Incident incident = incidentRepository.findById(incidentId)
                .filter(candidate -> candidate.getOwnerUserId().equals(ownerUserId))
                .orElseThrow(() -> new IncidentNotFoundException(incidentId));
        return toResponse(incident);
    }

    @Transactional(readOnly = true)
    public IncidentResponse getByEventKey(String eventKey) {
        return toResponse(incidentRepository.findByEventKey(eventKey)
                .orElseThrow(() -> new IncidentNotFoundException(eventKey)));
    }

    @Transactional(readOnly = true)
    public List<IncidentResponse> listOwned(Long ownerUserId, IncidentStatus status) {
        List<Incident> incidents = status == null
                ? incidentRepository.findTop100ByOwnerUserIdOrderByUpdatedAtDesc(ownerUserId)
                : incidentRepository.findTop100ByOwnerUserIdAndStatusOrderByUpdatedAtDesc(ownerUserId, status);
        return incidents.stream().map(this::toResponse).toList();
    }

    private IncidentResponse toResponse(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getEventKey(),
                incident.getInstanceId(),
                incident.getOwnerUserId(),
                incident.getServiceName(),
                incident.getEventType(),
                incident.getStatus(),
                incident.getTriggerReason(),
                incident.getEvidenceSnapshot(),
                incident.getRemediationTaskId(),
                incident.getDetectedAt(),
                incident.getCreatedAt(),
                incident.getUpdatedAt()
        );
    }

    public record CreatedIncident(IncidentResponse incident, boolean alreadyExists) {
    }
}
