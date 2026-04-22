-- V1__create_users_table.sql
-- Auth Service — initial schema migration

SET search_path TO auth_schema;

CREATE TABLE IF NOT EXISTS users (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(100)    NOT NULL,
    email               VARCHAR(150)    NOT NULL,
    phone               VARCHAR(15)     NOT NULL,
    password_hash       TEXT            NOT NULL,
    role                VARCHAR(20)     NOT NULL CHECK (role IN ('PATIENT','DOCTOR','ADMIN')),
    gender              VARCHAR(30),
    date_of_birth       DATE,
    status              VARCHAR(30)     NOT NULL DEFAULT 'ACTIVE'
                            CHECK (status IN ('ACTIVE','INACTIVE','SUSPENDED','PENDING_VERIFICATION')),
    email_verified      BOOLEAN         NOT NULL DEFAULT FALSE,
    phone_verified      BOOLEAN         NOT NULL DEFAULT FALSE,
    profile_picture_url TEXT,
    created_at          TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_phone UNIQUE (phone)
);

-- Indexes
CREATE INDEX idx_users_email  ON users(email);
CREATE INDEX idx_users_phone  ON users(phone);
CREATE INDEX idx_users_role   ON users(role);
CREATE INDEX idx_users_status ON users(status);

-- Trigger to auto-update updated_at
CREATE OR REPLACE FUNCTION auth_schema.update_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION auth_schema.update_updated_at();

-- Seed default admin
INSERT INTO users (name, email, phone, password_hash, role, status, email_verified)
VALUES (
    'Platform Admin',
    'admin@doctorfinder.com',
    '9999999999',
    '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQyCAFqNcJqEfBJXy6bUhzECy', -- password: Admin@1234
    'ADMIN',
    'ACTIVE',
    TRUE
) ON CONFLICT DO NOTHING;
