-- V1__create_doctor_schema.sql
SET search_path TO doctor_schema;

-- Doctors
CREATE TABLE IF NOT EXISTS doctors (
    id                   BIGSERIAL PRIMARY KEY,
    user_id              BIGINT        NOT NULL UNIQUE,
    name                 VARCHAR(100)  NOT NULL,
    specialization       VARCHAR(100)  NOT NULL,
    sub_specialization   VARCHAR(100),
    qualification        VARCHAR(255),
    experience_years     INT,
    consultation_fee     DECIMAL(10,2),
    online_fee           DECIMAL(10,2),
    bio                  TEXT,
    profile_picture_url  TEXT,
    rating               DECIMAL(3,1)  NOT NULL DEFAULT 0,
    total_reviews        INT           NOT NULL DEFAULT 0,
    total_appointments   INT           NOT NULL DEFAULT 0,
    status               VARCHAR(30)   NOT NULL DEFAULT 'PENDING_VERIFICATION'
                             CHECK (status IN ('PENDING_VERIFICATION','VERIFIED','ACTIVE','INACTIVE','SUSPENDED')),
    mci_number           VARCHAR(50)   UNIQUE,
    languages_spoken     VARCHAR(255),
    created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Clinics
CREATE TABLE IF NOT EXISTS clinics (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(150)  NOT NULL,
    address       TEXT          NOT NULL,
    city          VARCHAR(100)  NOT NULL,
    state         VARCHAR(100)  NOT NULL,
    pincode       VARCHAR(10),
    latitude      DECIMAL(9,6),
    longitude     DECIMAL(9,6),
    phone         VARCHAR(15),
    facilities    TEXT,
    working_hours VARCHAR(100),
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Doctor <-> Clinic (many-to-many)
CREATE TABLE IF NOT EXISTS doctor_clinics (
    id         BIGSERIAL PRIMARY KEY,
    doctor_id  BIGINT  NOT NULL REFERENCES doctors(id) ON DELETE CASCADE,
    clinic_id  BIGINT  NOT NULL REFERENCES clinics(id) ON DELETE CASCADE,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (doctor_id, clinic_id)
);

-- Schedules
CREATE TABLE IF NOT EXISTS schedules (
    id                   BIGSERIAL PRIMARY KEY,
    doctor_id            BIGINT  NOT NULL REFERENCES doctors(id) ON DELETE CASCADE,
    clinic_id            BIGINT,
    day_of_week          INT     NOT NULL CHECK (day_of_week BETWEEN 0 AND 6),
    start_time           TIME    NOT NULL,
    end_time             TIME    NOT NULL,
    slot_duration_minutes INT    NOT NULL DEFAULT 15,
    max_patients         INT     NOT NULL DEFAULT 20,
    consultation_type    VARCHAR(10) DEFAULT 'BOTH' CHECK (consultation_type IN ('ONLINE','OFFLINE','BOTH')),
    is_active            BOOLEAN NOT NULL DEFAULT TRUE
);

-- Time Slots
CREATE TABLE IF NOT EXISTS time_slots (
    id                BIGSERIAL PRIMARY KEY,
    doctor_id         BIGINT   NOT NULL,
    clinic_id         BIGINT,
    schedule_id       BIGINT   REFERENCES schedules(id),
    slot_date         DATE     NOT NULL,
    start_time        TIME     NOT NULL,
    end_time          TIME     NOT NULL,
    is_booked         BOOLEAN  NOT NULL DEFAULT FALSE,
    is_blocked        BOOLEAN  NOT NULL DEFAULT FALSE,
    appointment_id    BIGINT   UNIQUE,
    consultation_type VARCHAR(10),
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version           BIGINT   NOT NULL DEFAULT 0
);

-- Indexes
CREATE INDEX idx_doctor_spec     ON doctors(specialization);
CREATE INDEX idx_doctor_status   ON doctors(status);
CREATE INDEX idx_doctor_rating   ON doctors(rating DESC);
CREATE INDEX idx_slot_doctor_date ON time_slots(doctor_id, slot_date);
CREATE INDEX idx_slot_booked      ON time_slots(is_booked) WHERE is_booked = FALSE;

-- Auto-update trigger
CREATE OR REPLACE FUNCTION doctor_schema.update_updated_at()
RETURNS TRIGGER AS $$ BEGIN NEW.updated_at = CURRENT_TIMESTAMP; RETURN NEW; END; $$ LANGUAGE plpgsql;

CREATE TRIGGER trg_doctors_updated_at BEFORE UPDATE ON doctors
    FOR EACH ROW EXECUTE FUNCTION doctor_schema.update_updated_at();
