-- One-time links now point to a whole folder (read and/or upload), replacing the per-file download tokens
DROP TABLE download_token;

CREATE TABLE folder_link (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    token VARCHAR(36) NOT NULL,
    folder_id BIGINT NOT NULL,
    can_read BOOLEAN NOT NULL DEFAULT TRUE,
    can_upload BOOLEAN NOT NULL DEFAULT FALSE,
    created_by VARCHAR(255),
    created_by_name VARCHAR(255),
    created_at DATETIME NOT NULL,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    used_at DATETIME NULL,
    used_by VARCHAR(255) NULL,
    used_by_name VARCHAR(255) NULL,
    used_by_cvr VARCHAR(8) NULL,
    used_by_cpr VARCHAR(10) NULL,
    CONSTRAINT fk_folder_link_folder FOREIGN KEY (folder_id) REFERENCES folder(id) ON DELETE CASCADE,
    UNIQUE KEY uk_folder_link_token (token),
    INDEX idx_folder_link_folder_expires (folder_id, expires_at),
    INDEX idx_folder_link_used_expires (used, expires_at)
);

-- Needed to notify the folder owner when a file is uploaded through a one-time link
ALTER TABLE users ADD COLUMN email VARCHAR(255) NULL;
