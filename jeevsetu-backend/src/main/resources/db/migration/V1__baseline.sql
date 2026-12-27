-- JeevSetu database, version 1: all 9 tables.
--
-- Flyway runs the files in this folder in order (V1, V2, ...) and remembers which ones it ran
-- in its own table "flyway_schema_history". A new change to the tables = a new file (V3__..., V4__...),
-- never an edit of an old file.
--
-- This file was made from the Java classes in com.jeevsetu.models (it is exactly what Hibernate creates
-- for them on MySQL 8, dumped with mysqldump). A database that already has these tables from before
-- Flyway is NOT run through this file: it is taken as "version 1" (spring.flyway.baseline-on-migrate)
-- and V2 then brings it up to date.
--
-- CHARSET=utf8mb4 on every table: text in any language is saved correctly
-- (names and cities may be typed in Marathi or Hindi, see Forms.NAME).
-- bit(1) = true / false.  datetime(6) = date and time.  The FK... and UK... names are the ones Hibernate gives.

-- People who can log in
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(40) DEFAULT NULL,
  `email` varchar(60) NOT NULL,
  `password` varchar(100) DEFAULT NULL,
  `phone` varchar(10) DEFAULT NULL,
  `city` varchar(40) DEFAULT NULL,
  `address` varchar(200) DEFAULT NULL,
  `role` varchar(10) DEFAULT NULL,
  `verified` bit(1) NOT NULL,
  `active` bit(1) NOT NULL,
  `demo_account` bit(1) NOT NULL,
  `latitude` double DEFAULT NULL,
  `longitude` double DEFAULT NULL,
  `location_name` varchar(80) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `password_changed_at` datetime(6) DEFAULT NULL,
  `failed_logins` int NOT NULL,
  `locked_until` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  KEY `idx_users_place` (`latitude`,`longitude`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Vet hospitals, NGOs, shelters
CREATE TABLE `clinics` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(80) DEFAULT NULL,
  `type` varchar(10) DEFAULT NULL,
  `area` varchar(40) DEFAULT NULL,
  `address` varchar(200) DEFAULT NULL,
  `city` varchar(40) DEFAULT NULL,
  `phone` varchar(16) DEFAULT NULL,
  `latitude` double DEFAULT NULL,
  `longitude` double DEFAULT NULL,
  `open24h` bit(1) NOT NULL,
  `demo` bit(1) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Phone numbers like 112 and the forest department
CREATE TABLE `helplines` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(60) DEFAULT NULL,
  `kind` varchar(16) DEFAULT NULL,
  `city` varchar(40) DEFAULT NULL,
  `phone` varchar(16) DEFAULT NULL,
  `demo` bit(1) NOT NULL,
  `sample` bit(1) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The pictures themselves (data) and a small copy for lists (thumb)
CREATE TABLE `photos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content_type` varchar(30) DEFAULT NULL,
  `data` longblob,
  `thumb` mediumblob,
  `demo` bit(1) NOT NULL,
  `hidden` bit(1) NOT NULL,
  `owner_id` bigint DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- One row = one SOS
CREATE TABLE `rescue_cases` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `version` bigint NOT NULL,
  `animal` varchar(10) DEFAULT NULL,
  `animal_other` varchar(40) DEFAULT NULL,
  `problem` varchar(12) DEFAULT NULL,
  `urgency` varchar(10) DEFAULT NULL,
  `status` varchar(8) DEFAULT NULL,
  `note` varchar(300) DEFAULT NULL,
  `address` varchar(200) DEFAULT NULL,
  `landmark` varchar(80) DEFAULT NULL,
  `city` varchar(40) DEFAULT NULL,
  `latitude` double DEFAULT NULL,
  `longitude` double DEFAULT NULL,
  `photo_id` bigint DEFAULT NULL,
  `reporter_id` bigint DEFAULT NULL,
  `helper_id` bigint DEFAULT NULL,
  `reached` bit(1) NOT NULL,
  `clinic_id` bigint DEFAULT NULL,
  `clinic_other` varchar(100) DEFAULT NULL,
  `close_reason` varchar(16) DEFAULT NULL,
  `safe_note` varchar(300) DEFAULT NULL,
  `removed` bit(1) NOT NULL,
  `removed_reason` varchar(200) DEFAULT NULL,
  `flag_count` int NOT NULL,
  `reviewed` bit(1) NOT NULL,
  `demo` bit(1) NOT NULL,
  `alerted_again` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `going_at` datetime(6) DEFAULT NULL,
  `reached_at` datetime(6) DEFAULT NULL,
  `release_at` datetime(6) DEFAULT NULL,
  `at_vet_at` datetime(6) DEFAULT NULL,
  `safe_at` datetime(6) DEFAULT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_cases_near` (`removed`,`status`,`latitude`,`longitude`),
  KEY `idx_cases_photo` (`photo_id`),
  KEY `FKov5dit0pfp2iestax6ke65oew` (`clinic_id`),
  KEY `FKs8dhakv9vaccos7m74dj1teb0` (`helper_id`),
  KEY `FKnc80omqsndf90eub1srdovu50` (`reporter_id`),
  CONSTRAINT `FKnc80omqsndf90eub1srdovu50` FOREIGN KEY (`reporter_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKov5dit0pfp2iestax6ke65oew` FOREIGN KEY (`clinic_id`) REFERENCES `clinics` (`id`),
  CONSTRAINT `FKs8dhakv9vaccos7m74dj1teb0` FOREIGN KEY (`helper_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The timeline of an SOS
CREATE TABLE `case_updates` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `case_id` bigint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `text` varchar(500) DEFAULT NULL,
  `photo_id` bigint DEFAULT NULL,
  `type` varchar(6) DEFAULT NULL,
  `demo` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_updates_photo` (`photo_id`),
  KEY `FKjy3am6ta3i4963qxk10a7ium7` (`case_id`),
  KEY `FKocfgwp7935gj4bs7undra43xq` (`user_id`),
  CONSTRAINT `FKjy3am6ta3i4963qxk10a7ium7` FOREIGN KEY (`case_id`) REFERENCES `rescue_cases` (`id`),
  CONSTRAINT `FKocfgwp7935gj4bs7undra43xq` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- "This SOS looks fake": one per person per SOS (the unique key)
CREATE TABLE `case_flags` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `case_id` bigint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `reason` varchar(200) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKdg8ocowi52v3gifmev71wn13g` (`case_id`,`user_id`),
  KEY `FKt6bm1x2jcu206cyqt8fn023jv` (`user_id`),
  CONSTRAINT `FK2nv8urxw882exfewk78oo5r4c` FOREIGN KEY (`case_id`) REFERENCES `rescue_cases` (`id`),
  CONSTRAINT `FKt6bm1x2jcu206cyqt8fn023jv` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The bell
CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `message` varchar(200) DEFAULT NULL,
  `link` varchar(100) DEFAULT NULL,
  `seen` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_notif_user_seen` (`user_id`,`seen`),
  CONSTRAINT `FK9y21adhxn0ayjhfocscqox7bh` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The 6-digit email codes
CREATE TABLE `otp_codes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(60) DEFAULT NULL,
  `code` varchar(6) DEFAULT NULL,
  `purpose` varchar(16) DEFAULT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `used` bit(1) NOT NULL,
  `attempts` int NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_otp_email_purpose` (`email`,`purpose`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
