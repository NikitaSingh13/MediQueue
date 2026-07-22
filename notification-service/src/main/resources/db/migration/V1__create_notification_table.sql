CREATE TABLE notifications
(
    id                  BIGSERIAL PRIMARY KEY,
    notification_id     VARCHAR(20) UNIQUE,
    patient_id          VARCHAR(20)   NOT NULL,
    recipient_email     VARCHAR(255)  NOT NULL,
    subject             VARCHAR(255)  NOT NULL,
    message             VARCHAR(2000) NOT NULL,
    notification_type   VARCHAR(20)   NOT NULL,
    notification_status VARCHAR(20)   NOT NULL,
    created_at          TIMESTAMP(6)  NOT NULL,
    updated_at          TIMESTAMP(6)  NOT NULL,
    version             BIGINT        NOT NULL DEFAULT 0
);
