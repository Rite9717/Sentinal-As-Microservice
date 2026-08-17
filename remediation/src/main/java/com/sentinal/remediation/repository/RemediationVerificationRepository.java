package com.sentinal.remediation.repository;

import com.sentinal.remediation.model.RemediationVerification;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RemediationVerificationRepository extends JpaRepository<RemediationVerification, Long> {

    Optional<RemediationVerification> findByTask_Id(Long taskId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select verification from RemediationVerification verification where verification.task.id = :taskId")
    Optional<RemediationVerification> findByTaskIdForUpdate(@Param("taskId") Long taskId);
}
