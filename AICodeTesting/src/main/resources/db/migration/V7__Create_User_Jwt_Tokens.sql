CREATE TABLE IF NOT EXISTS user_jwt_tokens (
    user_id VARCHAR(255) NOT NULL,
    jti VARCHAR(64) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at DATETIME(6) NULL,
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_user_jwt_tokens_jti (jti),
    UNIQUE KEY uk_user_jwt_tokens_hash (token_hash)
);
