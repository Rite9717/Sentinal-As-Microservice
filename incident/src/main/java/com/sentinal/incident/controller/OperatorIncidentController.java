package com.sentinal.incident.controller;

import com.sentinal.incident.dto.IncidentResponse;
import com.sentinal.incident.model.IncidentStatus;
import com.sentinal.incident.service.IncidentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/incidents")
public class OperatorIncidentController {

    private final IncidentService incidentService;

    public OperatorIncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public List<IncidentResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) IncidentStatus status
    ) {
        return incidentService.listOwned(currentUserId(jwt), status);
    }

    @GetMapping("/{incidentId}")
    public IncidentResponse get(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return incidentService.getOwned(incidentId, currentUserId(jwt));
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
}
