CREATE TABLE IF NOT EXISTS latest_metrics (
    id BIGINT NOT NULL AUTO_INCREMENT,
    instance_db_id BIGINT NULL,
    owner_user_id BIGINT NULL,
    instance_id VARCHAR(255) NULL,
    region VARCHAR(255) NULL,
    cpu_usage DOUBLE NULL,
    memory_usage DOUBLE NULL,
    disk_usage DOUBLE NULL,
    valid BIT(1) NULL,
    error_message VARCHAR(255) NULL,
    collected_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS monitored_service_health (
    id BIGINT NOT NULL AUTO_INCREMENT,
    instance_db_id BIGINT NOT NULL,
    ec2_instance_id VARCHAR(30) NOT NULL,
    owner_user_id BIGINT NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    last_status VARCHAR(20) NOT NULL,
    consecutive_failures INT NOT NULL,
    episode_key VARCHAR(200) NULL,
    episode_started_at DATETIME(6) NULL,
    dispatch_pending BIT(1) NOT NULL,
    remediation_dispatched BIT(1) NOT NULL,
    remediation_task_id BIGINT NULL,
    last_error VARCHAR(1000) NULL,
    last_checked_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_health_instance_service (instance_db_id, service_name),
    KEY idx_service_health_dispatch (dispatch_pending, remediation_dispatched)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS dispatch_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_key VARCHAR(200) NOT NULL,
    payload TEXT NOT NULL,
    destination VARCHAR(200) NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempt_count INT NOT NULL,
    last_error VARCHAR(2000) NULL,
    created_at DATETIME(6) NOT NULL,
    published_at DATETIME(6) NULL,
    next_attempt_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dispatch_outbox_event_key (event_key),
    KEY idx_dispatch_outbox_status_next (status, next_attempt_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
