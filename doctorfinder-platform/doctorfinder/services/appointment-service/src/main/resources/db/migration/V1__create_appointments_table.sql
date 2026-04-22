-- V1__create_appointments_table.sql
SET search_path TO appointment_schema;

CREATE TABLE IF NOT EXISTS appointments (
    id                   BIGSERIAL PRIMARY KEY,
    patient_id           BIGINT       NOT NULL,
    doctor_id            BIGINT       NOT NULL,
    clinic_id            BIGINT,
    time_slot_id         BIGINT       NOT NULL UNIQUE,
    appointment_date     DATE         NOT NULL,
    start_time           TIME         NOT NULL,
    end_time             TIME         NOT NULL,
    status               VARCHAR(20)  NOT NULL DEFAULT 'BOOKED'
                             CHECK (status IN ('BOOKED','CONFIRMED','COMPLETED','CANCELLED','NO_SHOW')),
    consultation_type    VARCHAR(10)  NOT NULL CHECK (consultation_type IN ('ONLINE','OFFLINE')),
    patient_notes        TEXT,
    doctor_notes         TEXT,
    cancellation_reason  VARCHAR(500),
    cancelled_by         VARCHAR(20),
    reminder_sent        BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_appt_patient      ON appointments(patient_id);
CREATE INDEX idx_appt_doctor       ON appointments(doctor_id);
CREATE INDEX idx_appt_doctor_date  ON appointments(doctor_id, appointment_date);
CREATE INDEX idx_appt_status       ON appointments(status);
CREATE INDEX idx_appt_date         ON appointments(appointment_date);

CREATE OR REPLACE FUNCTION appointment_schema.update_updated_at()
RETURNS TRIGGER AS $$ BEGIN NEW.updated_at = CURRENT_TIMESTAMP; RETURN NEW; END; $$ LANGUAGE plpgsql;

CREATE TRIGGER trg_appointments_updated_at BEFORE UPDATE ON appointments
    FOR EACH ROW EXECUTE FUNCTION appointment_schema.update_updated_at();
