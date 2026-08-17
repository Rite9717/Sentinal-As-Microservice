package com.sentinal.instance.repository;

import com.sentinal.instance.model.InstanceRemediationPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InstanceRemediationPolicyRepository extends JpaRepository<InstanceRemediationPolicy, Long> {

    Optional<InstanceRemediationPolicy> findByInstance_Id(Long instanceId);
}
