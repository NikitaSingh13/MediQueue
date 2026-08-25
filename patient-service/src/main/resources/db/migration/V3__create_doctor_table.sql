CREATE TABLE doctors
(
    id         BIGSERIAL PRIMARY KEY,
    doctor_id  VARCHAR(50)  NOT NULL UNIQUE,
    name       VARCHAR(150) NOT NULL,
    email      VARCHAR(255) NOT NULL UNIQUE,
    department VARCHAR(100) NOT NULL,
    active     BOOLEAN      NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX idx_doctors_department_active
    ON doctors (department, active, doctor_id);
