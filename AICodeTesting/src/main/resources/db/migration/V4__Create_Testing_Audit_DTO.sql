CREATE TABLE IF NOT EXISTS testing_auditdto (
    username VARCHAR(255) NOT NULL,
    credit_used DECIMAL(38,2) DEFAULT NULL,
    datetime DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (username)
);
