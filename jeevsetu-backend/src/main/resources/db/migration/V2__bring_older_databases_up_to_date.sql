-- Version 2: for a database that was made BEFORE Flyway (by Hibernate's ddl-auto=update).
-- Such a database is taken as "version 1" without running V1, so it may miss the newer columns and
-- indexes and may still have MySQL ENUM columns. This file adds what is missing.
-- On a brand-new database (V1 just made everything) every step here finds nothing to do.
--
-- MySQL has no "ADD COLUMN IF NOT EXISTS", so three small helper procedures look in
-- information_schema first. That makes this file safe to run on any older copy.

DELIMITER //

CREATE PROCEDURE jeevsetu_add_column(IN tableName VARCHAR(64), IN columnName VARCHAR(64), IN definition VARCHAR(200))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = DATABASE() AND table_name = tableName AND column_name = columnName) THEN
        SET @sql = CONCAT('ALTER TABLE `', tableName, '` ADD COLUMN `', columnName, '` ', definition);
        PREPARE statement FROM @sql;
        EXECUTE statement;
        DEALLOCATE PREPARE statement;
    END IF;
END //

CREATE PROCEDURE jeevsetu_add_index(IN tableName VARCHAR(64), IN indexName VARCHAR(64), IN columnList VARCHAR(200))
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                   WHERE table_schema = DATABASE() AND table_name = tableName AND index_name = indexName) THEN
        SET @sql = CONCAT('CREATE INDEX `', indexName, '` ON `', tableName, '` (', columnList, ')');
        PREPARE statement FROM @sql;
        EXECUTE statement;
        DEALLOCATE PREPARE statement;
    END IF;
END //

CREATE PROCEDURE jeevsetu_drop_index(IN tableName VARCHAR(64), IN indexName VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = tableName AND index_name = indexName) THEN
        SET @sql = CONCAT('DROP INDEX `', indexName, '` ON `', tableName, '`');
        PREPARE statement FROM @sql;
        EXECUTE statement;
        DEALLOCATE PREPARE statement;
    END IF;
END //

DELIMITER ;

-- 1) New columns (b'0' = false for the rows that are already there)
CALL jeevsetu_add_column('rescue_cases', 'release_at',    'datetime(6) DEFAULT NULL');
CALL jeevsetu_add_column('rescue_cases', 'alerted_again', "bit(1) NOT NULL DEFAULT b'0'");
CALL jeevsetu_add_column('case_updates', 'demo',          "bit(1) NOT NULL DEFAULT b'0'");
CALL jeevsetu_add_column('photos',       'demo',          "bit(1) NOT NULL DEFAULT b'0'");
CALL jeevsetu_add_column('photos',       'thumb',         'mediumblob');
CALL jeevsetu_add_column('photos',       'hidden',        "bit(1) NOT NULL DEFAULT b'0'");
CALL jeevsetu_add_column('photos',       'owner_id',      'bigint DEFAULT NULL');
CALL jeevsetu_add_column('helplines',    'demo',          "bit(1) NOT NULL DEFAULT b'0'");
CALL jeevsetu_add_column('helplines',    'sample',        "bit(1) NOT NULL DEFAULT b'0'");

-- 2) ENUM columns become plain text. With ENUM, a new value in the Java enum (say a new animal)
--    could not be saved until the table was changed. The values already saved stay as they are.
ALTER TABLE `users`        MODIFY `role`         varchar(10) DEFAULT NULL;
ALTER TABLE `clinics`      MODIFY `type`         varchar(10) DEFAULT NULL;
ALTER TABLE `helplines`    MODIFY `kind`         varchar(16) DEFAULT NULL;
ALTER TABLE `case_updates` MODIFY `type`         varchar(6)  DEFAULT NULL;
ALTER TABLE `rescue_cases` MODIFY `animal`       varchar(10) DEFAULT NULL,
                           MODIFY `problem`      varchar(12) DEFAULT NULL,
                           MODIFY `urgency`      varchar(10) DEFAULT NULL,
                           MODIFY `status`       varchar(8)  DEFAULT NULL,
                           MODIFY `close_reason` varchar(16) DEFAULT NULL;

-- 3) Indexes: one for "active SOS near me" (it replaces two older ones), one for the bell's unseen count
CALL jeevsetu_add_index('rescue_cases',  'idx_cases_near',      '`removed`,`status`,`latitude`,`longitude`');
CALL jeevsetu_drop_index('rescue_cases', 'idx_cases_removed_status');
CALL jeevsetu_drop_index('rescue_cases', 'idx_cases_place');
CALL jeevsetu_add_index('notifications', 'idx_notif_user_seen', '`user_id`,`seen`');

-- 4) Fill the new columns for the rows that are already there
--    emails are always compared in lower case now
UPDATE `users` SET `email` = LOWER(`email`) WHERE `email` <> LOWER(`email`);
--    a photo remembers the reporter of its SOS, and is hidden while that SOS is removed (sample photos never)
UPDATE `photos` p JOIN `rescue_cases` c ON c.`photo_id` = p.`id`
   SET p.`owner_id` = c.`reporter_id`, p.`hidden` = (c.`removed` = b'1' AND p.`demo` = b'0')
 WHERE p.`owner_id` IS NULL;
UPDATE `photos` p JOIN `case_updates` u ON u.`photo_id` = p.`id` JOIN `rescue_cases` c ON c.`id` = u.`case_id`
   SET p.`owner_id` = c.`reporter_id`, p.`hidden` = (c.`removed` = b'1' AND p.`demo` = b'0')
 WHERE p.`owner_id` IS NULL;

-- the helpers are not needed any more
DROP PROCEDURE jeevsetu_add_column;
DROP PROCEDURE jeevsetu_add_index;
DROP PROCEDURE jeevsetu_drop_index;
