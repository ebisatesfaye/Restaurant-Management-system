-- Migration 001: Add optional user profile columns (idempotent for MySQL 8.x)
USE restaurant_management;

SET @db := DATABASE();

SET @stmt := (
    SELECT IF(
        EXISTS (
            SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'users' AND COLUMN_NAME = 'phone'
        ),
        'SELECT 1',
        'ALTER TABLE users ADD COLUMN phone VARCHAR(40) DEFAULT NULL AFTER role'
    )
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt := (
    SELECT IF(
        EXISTS (
            SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'users' AND COLUMN_NAME = 'address'
        ),
        'SELECT 1',
        'ALTER TABLE users ADD COLUMN address VARCHAR(255) DEFAULT NULL AFTER phone'
    )
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt := (
    SELECT IF(
        EXISTS (
            SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'users' AND COLUMN_NAME = 'bio'
        ),
        'SELECT 1',
        'ALTER TABLE users ADD COLUMN bio TEXT DEFAULT NULL AFTER address'
    )
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;
