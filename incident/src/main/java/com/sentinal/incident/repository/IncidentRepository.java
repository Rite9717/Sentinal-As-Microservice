package com.sentinal.incident.repository;

import com.sentinal.incident.model.Incident;
import com.sentinal.incident.model.IncidentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    Optional<Incident> findByEventKey(String eventKey);

    List<Incident> findTop100ByOwnerUserIdOrderByUpdatedAtDesc(Long ownerUserId);

    List<Incident> findTop100ByOwnerUserIdAndStatusOrderByUpdatedAtDesc(Long ownerUserId, IncidentStatus status);
}
