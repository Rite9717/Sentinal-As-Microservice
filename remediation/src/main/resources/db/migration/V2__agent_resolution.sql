ALTER TABLE remediation_task
    ADD COLUMN agent_acted BIT(1) NOT NULL DEFAULT 0,
    ADD COLUMN agent_summary TEXT NULL,
    ADD COLUMN human_interventions TEXT NULL;
