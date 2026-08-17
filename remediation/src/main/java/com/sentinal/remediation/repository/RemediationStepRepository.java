package com.sentinal.remediation.repository;

import com.sentinal.remediation.model.RemediationStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RemediationStepRepository extends JpaRepository<RemediationStep, Long> {

    List<RemediationStep> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);
}
