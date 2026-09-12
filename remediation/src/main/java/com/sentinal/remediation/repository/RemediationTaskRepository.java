package com.sentinal.remediation.repository;

import com.sentinal.remediation.model.RemediationTask;
import com.sentinal.remediation.model.RemediationStatus;
import com.sentinal.remediation.model.RunbookKey;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RemediationTaskRepository extends JpaRepository<RemediationTask, Long> {

    Optional<RemediationTask> findByEventKey(String eventKey);

    long countByOwnerUserIdAndStatusIn(Long ownerUserId, Collection<RemediationStatus> statuses);

    boolean existsByInstanceIdAndRunbookKeyAndStatusIn(
            Long instanceId,
            RunbookKey runbookKey,
            Collection<RemediationStatus> statuses
    );

    List<RemediationTask> findTop100ByStatusInOrderByUpdatedAtAsc(Collection<RemediationStatus> statuses);

    List<RemediationTask> findTop100ByOwnerUserIdOrderByUpdatedAtDesc(Long ownerUserId);

    List<RemediationTask> findTop100ByOwnerUserIdAndStatusOrderByUpdatedAtDesc(
            Long ownerUserId,
            RemediationStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select task from RemediationTask task where task.id = :id")
    Optional<RemediationTask> findByIdForUpdate(@Param("id") Long id);
}
