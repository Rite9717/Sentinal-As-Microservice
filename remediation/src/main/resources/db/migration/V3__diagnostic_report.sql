ALTER TABLE remediation_task
    ADD COLUMN diagnostic_report TEXT NULL,
    ADD COLUMN diagnosed_at DATETIME(6) NULL;
