-- Hasta aquí, parte del esquema lo creaba Hibernate (ddl-auto=update). Esta
-- migración lo deja escrito para que Hibernate solo lo valide. En una base que
-- ya tiene las columnas no cambia nada.

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'street_address') > 0,
              'SELECT 1', 'ALTER TABLE users ADD COLUMN street_address VARCHAR(255)');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'city') > 0,
              'SELECT 1', 'ALTER TABLE users ADD COLUMN city VARCHAR(255)');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'state') > 0,
              'SELECT 1', 'ALTER TABLE users ADD COLUMN state VARCHAR(255)');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'zip_code') > 0,
              'SELECT 1', 'ALTER TABLE users ADD COLUMN zip_code VARCHAR(255)');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'country') > 0,
              'SELECT 1', 'ALTER TABLE users ADD COLUMN country VARCHAR(255)');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Los id de usuario pasan a BIGINT, como el resto; la clave foránea se quita y se vuelve a poner.
ALTER TABLE partial_tokens DROP FOREIGN KEY partial_tokens_ibfk_1;
ALTER TABLE users
    MODIFY id BIGINT NOT NULL AUTO_INCREMENT,
    MODIFY birth_date DATE,
    MODIFY created_at DATE NOT NULL DEFAULT (CURRENT_DATE);
ALTER TABLE partial_tokens MODIFY user_id BIGINT NOT NULL;
ALTER TABLE partial_tokens
    ADD CONSTRAINT fk_partial_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

-- Hibernate había convertido el precio en DOUBLE, que no es exacto para dinero.
UPDATE plans SET price = 0 WHERE price IS NULL;
ALTER TABLE plans MODIFY price DECIMAL(10, 2) NOT NULL;
