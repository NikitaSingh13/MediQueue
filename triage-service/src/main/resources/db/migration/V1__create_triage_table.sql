CREATE TABLE triages
(
    id                     BIGSERIAL PRIMARY KEY,
    triage_id              VARCHAR(20) UNIQUE,
    patient_id             VARCHAR(20)   NOT NULL UNIQUE,
    severity               VARCHAR(20)   NOT NULL,
    status                 VARCHAR(30)   NOT NULL,
    priority_score         INTEGER       NOT NULL,
    estimated_wait_minutes INTEGER       NOT NULL,
    symptoms               VARCHAR(1000) NOT NULL,
    assigned_doctor        VARCHAR(100),
    department             VARCHAR(100)  NOT NULL,
    created_at             TIMESTAMP(6)  NOT NULL,
    updated_at             TIMESTAMP(6)  NOT NULL,
    version                BIGINT        NOT NULL DEFAULT 0
);
