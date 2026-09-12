CREATE TABLE IF NOT EXISTS instances (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_user_id BIGINT NULL,
    aws_account_id VARCHAR(255) NULL,
    instance_id VARCHAR(255) NULL,
    region VARCHAR(255) NULL,
    name VARCHAR(255) NULL,
    state VARCHAR(255) NULL,
    created_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    onboarding_state VARCHAR(255) NULL,
    role_arn VARCHAR(255) NULL,
    external_id VARCHAR(255) NULL,
    prometheus_url VARCHAR(255) NULL,
    grafana_url VARCHAR(255) NULL,
    node_exporter_status VARCHAR(255) NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS instance_remediation_policy (
    id BIGINT NOT NULL AUTO_INCREMENT,
    instance_id BIGINT NOT NULL,
    enabled BIT(1) NOT NULL,
    profile VARCHAR(40) NOT NULL,
    ssm_connection_state VARCHAR(40) NOT NULL,
    ssm_verified_at DATETIME(6) NULL,
    ssm_error VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_remediation_policy_instance (instance_id),
    KEY idx_remediation_policy_enabled (enabled),
    CONSTRAINT fk_remediation_policy_instance FOREIGN KEY (instance_id) REFERENCES instances (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS instance_remediation_allowed_service (
    policy_id BIGINT NOT NULL,
    service_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (policy_id, service_name),
    CONSTRAINT fk_allowed_service_policy FOREIGN KEY (policy_id) REFERENCES instance_remediation_policy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
