CREATE TABLE appointments
(
    id                 BIGSERIAL PRIMARY KEY,
    appointment_id     VARCHAR(20) UNIQUE,
    patient_id         VARCHAR(20) NOT NULL,
    doctor_id          VARCHAR(50) NOT NULL,
    appointment_date   DATE        NOT NULL,
    appointment_time   TIME        NOT NULL,
    appointment_status VARCHAR(20) NOT NULL,
    created_at         TIMESTAMP(6) NOT NULL,
    updated_at         TIMESTAMP(6) NOT NULL,
    version            BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT fk_appointments_patient
        FOREIGN KEY (patient_id) REFERENCES patients (patient_id),
    CONSTRAINT uk_appointments_doctor_slot
        UNIQUE (doctor_id, appointment_date, appointment_time)
);

CREATE INDEX idx_appointments_patient_id
    ON appointments (patient_id);
