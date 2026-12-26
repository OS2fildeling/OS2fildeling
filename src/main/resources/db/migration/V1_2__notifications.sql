-- Ensure municipality CVR is unique (natural key)
ALTER TABLE municipality ADD UNIQUE KEY uk_municipality_cvr (cvr);

-- Email/notification templates (scoped per municipality; defaults are in EmailTemplateType enum)
CREATE TABLE email_templates (
    id               BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    title            VARCHAR(255) NOT NULL,
    message          MEDIUMTEXT NOT NULL,
    template_type    VARCHAR(64) NOT NULL,
    enabled          BOOLEAN NOT NULL DEFAULT FALSE,
    municipality_cvr VARCHAR(8) NOT NULL,

    UNIQUE KEY uk_email_template_type_municipality (template_type, municipality_cvr)
);

-- Message queue for async delivery (e-boks)
CREATE TABLE message_queue (
    id                BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    subject           VARCHAR(255) NOT NULL,
    message           MEDIUMTEXT NOT NULL,
    cpr               VARCHAR(10),
    cvr               VARCHAR(8) NOT NULL,
    sender_name       VARCHAR(255) NOT NULL,
    email             VARCHAR(255),
    delivery_tts      DATETIME NOT NULL,
    operator_approved BOOLEAN NOT NULL DEFAULT FALSE,
    email_template_id BIGINT NULL,

    CONSTRAINT fk_message_queue_email_template FOREIGN KEY (email_template_id) REFERENCES email_templates(id)
);
