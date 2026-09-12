package com.sentinal.incident.controller;

import com.sentinal.incident.dto.CreateIncidentRequest;
import com.sentinal.incident.dto.IncidentResponse;
import com.sentinal.incident.dto.UpdateIncidentRequest;
import com.sentinal.incident.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents/internal")
public class InternalIncidentController {

    private final IncidentService incidentService;

    public InternalIncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> create(@Valid @RequestBody CreateIncidentRequest request) {
        IncidentService.CreatedIncident created = incidentService.create(request);
        return ResponseEntity.status(created.alreadyExists() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(created.incident());
    }

    @GetMapping("/{incidentId}")
    public IncidentResponse get(@PathVariable Long incidentId) {
        return incidentService.get(incidentId);
    }

    @GetMapping("/by-event-key")
    public IncidentResponse getByEventKey(@RequestParam String eventKey) {
        return incidentService.getByEventKey(eventKey);
    }

    @PutMapping("/{incidentId}")
    public IncidentResponse update(
            @PathVariable Long incidentId,
            @RequestBody UpdateIncidentRequest request
    ) {
        return incidentService.update(incidentId, request);
    }
}
