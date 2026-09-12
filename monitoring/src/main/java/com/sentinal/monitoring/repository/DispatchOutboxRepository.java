package com.sentinal.monitoring.repository;

import com.sentinal.monitoring.model.DispatchOutbox;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DispatchOutboxRepository extends JpaRepository<DispatchOutbox, Long> {

    Optional<DispatchOutbox> findByEventKey(String eventKey);

    List<DispatchOutbox> findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            String status,
            LocalDateTime now
    );
}
