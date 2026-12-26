CREATE TABLE users (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    uuid VARCHAR(255) NOT NULL,
    name VARCHAR(255),
    user_id VARCHAR(255),
    cvr VARCHAR(8) NOT NULL,
    UNIQUE KEY uk_users_uuid_cvr (uuid, cvr),
    INDEX idx_users_cvr (cvr),
    INDEX idx_users_name (name)
);
