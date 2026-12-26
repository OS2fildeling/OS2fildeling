CREATE TABLE download_token (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    token VARCHAR(36) NOT NULL,
    file_id BIGINT NOT NULL,
    created_by VARCHAR(255),
    created_at DATETIME NOT NULL,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    used_at DATETIME NULL,
    used_by VARCHAR(255) NULL,
    used_by_name VARCHAR(255) NULL,
    used_by_cvr VARCHAR(8) NULL,
    used_by_cpr VARCHAR(10) NULL,
    CONSTRAINT fk_download_token_file FOREIGN KEY (file_id) REFERENCES file_metadata(id) ON DELETE CASCADE,
    UNIQUE KEY uk_download_token_token (token),
    INDEX idx_download_token_token (token),
    INDEX idx_download_token_file_id (file_id),
    INDEX idx_download_token_used_expires (used, expires_at)
);
