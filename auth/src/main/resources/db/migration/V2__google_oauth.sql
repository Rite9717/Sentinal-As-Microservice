ALTER TABLE users
    MODIFY COLUMN password VARCHAR(255) NULL,
    ADD COLUMN auth_provider VARCHAR(30) NOT NULL DEFAULT 'LOCAL',
    ADD COLUMN provider_user_id VARCHAR(255) NULL,
    ADD UNIQUE KEY uk_users_provider (auth_provider, provider_user_id);
