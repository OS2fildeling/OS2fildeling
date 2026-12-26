CREATE TABLE audit_log (
    id                     BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    operation              VARCHAR(50) NOT NULL,
    performed_by_user_id   VARCHAR(255),
    performed_by_user_name VARCHAR(255),
    performed_by_cvr       VARCHAR(8),
    municipality_cvr       VARCHAR(8) NOT NULL,
    ip_address             VARCHAR(45),
    folder_id              BIGINT,
    folder_name            VARCHAR(255),
    file_id                BIGINT,
    file_name              VARCHAR(255),
    target_cvr             VARCHAR(8),
    target_cvr_name        VARCHAR(255),
    target_cpr             VARCHAR(10),
    target_cpr_name        VARCHAR(255),
    details                VARCHAR(1000),
    timestamp              DATETIME NOT NULL,

    INDEX idx_audit_log_timestamp (timestamp),
    INDEX idx_audit_log_folder_id (folder_id),
    INDEX idx_audit_log_operation (operation)
);
