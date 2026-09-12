CREATE TABLE IF NOT EXISTS incident (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_key VARCHAR(200) NOT NULL,
    instance_id BIGINT NOT NULL,
    owner_user_id BIGINT NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    status VARCHAR(40) NOT NULL,
    trigger_reason VARCHAR(1000) NOT NULL,
    evidence_snapshot TEXT NULL,
    remediation_task_id BIGINT NULL,
    detected_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_incident_event_key (event_key),
    KEY idx_incident_owner (owner_user_id),
    KEY idx_incident_instance_status (instance_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
