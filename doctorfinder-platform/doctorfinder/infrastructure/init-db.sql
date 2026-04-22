-- DoctorFinder Platform — Database Initialization
-- Creates separate schemas for each microservice (schema-per-service isolation)

CREATE SCHEMA IF NOT EXISTS auth_schema;
CREATE SCHEMA IF NOT EXISTS user_schema;
CREATE SCHEMA IF NOT EXISTS doctor_schema;
CREATE SCHEMA IF NOT EXISTS appointment_schema;
CREATE SCHEMA IF NOT EXISTS payment_schema;

-- Grant all privileges to the main user
GRANT ALL PRIVILEGES ON SCHEMA auth_schema TO doctorfinder;
GRANT ALL PRIVILEGES ON SCHEMA user_schema TO doctorfinder;
GRANT ALL PRIVILEGES ON SCHEMA doctor_schema TO doctorfinder;
GRANT ALL PRIVILEGES ON SCHEMA appointment_schema TO doctorfinder;
GRANT ALL PRIVILEGES ON SCHEMA payment_schema TO doctorfinder;

-- Enum types (shared)
DO $$ BEGIN
    CREATE TYPE auth_schema.user_role AS ENUM ('PATIENT', 'DOCTOR', 'ADMIN');
EXCEPTION
    WHEN duplicate_object THEN NULL;
END $$;

DO $$ BEGIN
    CREATE TYPE appointment_schema.appointment_status AS ENUM ('BOOKED', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'NO_SHOW');
    CREATE TYPE appointment_schema.consultation_type AS ENUM ('ONLINE', 'OFFLINE');
EXCEPTION
    WHEN duplicate_object THEN NULL;
END $$;

DO $$ BEGIN
    CREATE TYPE payment_schema.payment_status AS ENUM ('PENDING', 'SUCCESS', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED');
EXCEPTION
    WHEN duplicate_object THEN NULL;
END $$;
