CREATE TABLE IF NOT EXISTS user_errors (
    user_id VARCHAR(255) NOT NULL,
    ip VARCHAR(200) NOT NULL,
    endpoint VARCHAR(300) NOT NULL,
    error_type VARCHAR(100) NOT NULL,
    status_code INT NOT NULL,
    reason TEXT,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id)
);

CREATE TABLE IF NOT EXISTS error_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id VARCHAR(255) NOT NULL,
    ip VARCHAR(200) NOT NULL,
    endpoint VARCHAR(300) NOT NULL,
    error_type VARCHAR(100) NOT NULL,
    status_code INT NOT NULL,
    reason TEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_error_logs_user_id_created_at (user_id, created_at),
    CONSTRAINT fk_error_logs_user_id FOREIGN KEY (user_id) REFERENCES user_errors (user_id) ON DELETE CASCADE
);
