package com.sentinal.monitoring.repository;

import com.sentinal.monitoring.model.MonitoredServiceHealth;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MonitoredServiceHealthRepository extends JpaRepository<MonitoredServiceHealth, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select health from MonitoredServiceHealth health
            where health.instanceDbId = :instanceDbId and health.serviceName = :serviceName
            """)
    Optional<MonitoredServiceHealth> findForUpdate(
            @Param("instanceDbId") Long instanceDbId,
            @Param("serviceName") String serviceName
    );
}
