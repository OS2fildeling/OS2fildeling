-- Municipality table
CREATE TABLE municipality (
    id       BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    name     VARCHAR(255) NOT NULL,
    cvr      VARCHAR(8) NULL,
    disabled BOOLEAN NOT NULL DEFAULT FALSE
);

-- Folders table
CREATE TABLE folder (
    id                  BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    name                VARCHAR(255) NOT NULL,
    description         VARCHAR(1024) NULL,
    s3_prefix           VARCHAR(255) NOT NULL UNIQUE,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    disabled            BOOLEAN NOT NULL DEFAULT FALSE,
    created_by_user_id  VARCHAR(255) NULL,
    municipality_cvr    VARCHAR(8) NOT NULL,

    INDEX idx_folder_municipality_cvr (municipality_cvr),
    INDEX idx_folder_created_by_user_id (created_by_user_id)
);

-- Folder CVR access (companies)
CREATE TABLE folder_cvr_access (
    id           BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    folder_id    BIGINT NOT NULL,
    cvr          VARCHAR(8) NOT NULL,
    name         VARCHAR(255),
    email        VARCHAR(255),
    access_level VARCHAR(10) NOT NULL DEFAULT 'WRITE',

    CONSTRAINT fk_folder_cvr_folder FOREIGN KEY (folder_id) REFERENCES folder(id) ON DELETE CASCADE,
    UNIQUE KEY uk_folder_cvr (folder_id, cvr)
);

-- Folder CPR access (citizens)
CREATE TABLE folder_cpr_access (
    id        BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    folder_id BIGINT NOT NULL,
    cpr       VARCHAR(10) NOT NULL,
    name      VARCHAR(255),

    CONSTRAINT fk_folder_cpr_access_folder FOREIGN KEY (folder_id) REFERENCES folder(id) ON DELETE CASCADE,
    CONSTRAINT uk_folder_cpr_access UNIQUE (folder_id, cpr)
);

-- Files metadata table
CREATE TABLE file_metadata (
    id            BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    folder_id     BIGINT NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type  VARCHAR(255) NULL,
    file_size     BIGINT NOT NULL DEFAULT 0,
    s3_key        VARCHAR(512) NOT NULL UNIQUE,
    uploaded_by   VARCHAR(255) NULL,
    uploaded_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_file_folder FOREIGN KEY (folder_id) REFERENCES folder(id) ON DELETE CASCADE,
    INDEX idx_file_folder (folder_id)
);
