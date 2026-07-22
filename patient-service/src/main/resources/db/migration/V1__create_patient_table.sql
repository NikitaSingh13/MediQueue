CREATE TABLE patients
(
    id            BIGSERIAL PRIMARY KEY,
    patient_id    VARCHAR(20)  UNIQUE,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(255) NOT NULL UNIQUE,
    phone         VARCHAR(20)  NOT NULL UNIQUE,
    gender        VARCHAR(20)  NOT NULL,
    date_of_birth DATE         NOT NULL,
    blood_group   VARCHAR(20),
    created_at    TIMESTAMP(6) NOT NULL,
    updated_at    TIMESTAMP(6) NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0
);
