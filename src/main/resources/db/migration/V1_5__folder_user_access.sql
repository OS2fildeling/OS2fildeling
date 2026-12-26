CREATE TABLE folder_user_access (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    folder_id BIGINT NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    user_name VARCHAR(255),
    access_level VARCHAR(10) NOT NULL DEFAULT 'WRITE',
    CONSTRAINT fk_folder_user_access_folder FOREIGN KEY (folder_id) REFERENCES folder(id) ON DELETE CASCADE,
    CONSTRAINT uk_folder_user_access UNIQUE (folder_id, user_id),
    INDEX idx_folder_user_access_user_id (user_id)
);
