-- V1__create_payments_table.sql
SET search_path TO payment_schema;

CREATE TABLE IF NOT EXISTS payments (
    id                    BIGSERIAL PRIMARY KEY,
    appointment_id        BIGINT        NOT NULL,
    patient_id            BIGINT        NOT NULL,
    doctor_id             BIGINT        NOT NULL,
    amount                DECIMAL(10,2) NOT NULL,
    currency              CHAR(3)       NOT NULL DEFAULT 'INR',
    status                VARCHAR(25)   NOT NULL DEFAULT 'PENDING'
                              CHECK (status IN ('PENDING','SUCCESS','FAILED','REFUNDED',
                                                'PARTIALLY_REFUNDED','REFUND_PENDING')),
    payment_method        VARCHAR(30)
                              CHECK (payment_method IN ('UPI','CARD','NET_BANKING','WALLET','EMI')),
    razorpay_order_id     VARCHAR(100)  UNIQUE,
    razorpay_payment_id   VARCHAR(100)  UNIQUE,
    razorpay_signature    VARCHAR(255),
    refund_id             VARCHAR(100),
    refund_amount         DECIMAL(10,2),
    refund_reason         VARCHAR(500),
    refunded_at           TIMESTAMP,
    failure_reason        VARCHAR(500),
    created_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_payment_appointment ON payments(appointment_id);
CREATE INDEX idx_payment_patient     ON payments(patient_id);
CREATE INDEX idx_payment_order       ON payments(razorpay_order_id);
CREATE INDEX idx_payment_status      ON payments(status);

CREATE OR REPLACE FUNCTION payment_schema.update_updated_at()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = CURRENT_TIMESTAMP; RETURN NEW; END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payments_updated_at
    BEFORE UPDATE ON payments
    FOR EACH ROW EXECUTE FUNCTION payment_schema.update_updated_at();
