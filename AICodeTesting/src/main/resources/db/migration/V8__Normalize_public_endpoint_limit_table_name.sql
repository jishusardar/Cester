DELIMITER $$

DROP PROCEDURE IF EXISTS normalize_public_endpoint_limit_table_name $$

CREATE PROCEDURE normalize_public_endpoint_limit_table_name()
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.tables
        WHERE TABLE_SCHEMA = DATABASE()
          AND BINARY TABLE_NAME = 'PUBLIC_ENDPOINT_LIMIT'
    ) AND NOT EXISTS (
        SELECT 1
        FROM information_schema.tables
        WHERE TABLE_SCHEMA = DATABASE()
          AND BINARY TABLE_NAME = 'public_endpoint_limit'
    ) THEN
        RENAME TABLE `PUBLIC_ENDPOINT_LIMIT` TO `public_endpoint_limit`;
    END IF;
END $$

DELIMITER ;

CALL normalize_public_endpoint_limit_table_name();
DROP PROCEDURE IF EXISTS normalize_public_endpoint_limit_table_name;
