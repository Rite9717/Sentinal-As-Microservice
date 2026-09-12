CREATE TABLE IF NOT EXISTS remediation_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_key VARCHAR(200) NOT NULL,
    instance_id BIGINT NOT NULL,
    incident_id BIGINT NULL,
    owner_user_id BIGINT NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    runbook_key VARCHAR(80) NOT NULL,
    risk VARCHAR(20) NOT NULL,
    status VARCHAR(40) NOT NULL,
    trigger_reason VARCHAR(1000) NOT NULL,
    runbook_version VARCHAR(40) NOT NULL,
    approval_required BIT(1) NOT NULL,
    planning_reason VARCHAR(1000) NOT NULL,
    aws_execution_id VARCHAR(200) NULL,
    failure_reason VARCHAR(2000) NULL,
    detected_at DATETIME(6) NULL,
    before_evidence TEXT NULL,
    execution_attempt_count INT NOT NULL,
    requested_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    approved_at DATETIME(6) NULL,
    execution_started_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    version BIGINT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_remediation_task_event_key (event_key),
    KEY idx_remediation_task_instance_status (instance_id, status),
    KEY idx_remediation_task_owner (owner_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS remediation_step (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    from_status VARCHAR(40) NULL,
    to_status VARCHAR(40) NOT NULL,
    actor_type VARCHAR(20) NOT NULL,
    actor_id VARCHAR(150) NULL,
    message VARCHAR(1000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_remediation_step_task_created (task_id, created_at),
    CONSTRAINT fk_remediation_step_task FOREIGN KEY (task_id) REFERENCES remediation_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS remediation_verification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    expected_service_status VARCHAR(50) NULL,
    observed_service_status VARCHAR(50) NULL,
    command_status VARCHAR(50) NULL,
    command_response_code INT NULL,
    stabilization_window_seconds INT NOT NULL,
    before_evidence TEXT NULL,
    after_evidence TEXT NULL,
    passed BIT(1) NULL,
    failure_reason VARCHAR(2000) NULL,
    attempt_count INT NOT NULL,
    consecutive_healthy_checks INT NOT NULL,
    started_at DATETIME(6) NOT NULL,
    deadline_at DATETIME(6) NOT NULL,
    last_checked_at DATETIME(6) NULL,
    verified_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_remediation_verification_task (task_id),
    KEY idx_remediation_verification_task (task_id),
    CONSTRAINT fk_remediation_verification_task FOREIGN KEY (task_id) REFERENCES remediation_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

DROP TRIGGER IF EXISTS remediation_step_immutable_update;
DROP TRIGGER IF EXISTS remediation_step_immutable_delete;
CREATE TRIGGER remediation_step_immutable_update
    BEFORE UPDATE ON remediation_step
    FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'remediation_step is append-only';
CREATE TRIGGER remediation_step_immutable_delete
    BEFORE DELETE ON remediation_step
    FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'remediation_step is append-only';
