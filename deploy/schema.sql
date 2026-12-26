
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_analyses` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category_suggestion` enum('ABONNEMENT','AUTRE','FACTURATION','INTERNET','RECHARGE','TELEPHONE') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `keywords` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `model` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `priority_suggestion` enum('CRITICAL','HIGH','LOW','MEDIUM') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `provider` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `sentiment` enum('NEGATIVE','NEUTRAL','POSITIVE','VERY_NEGATIVE','UNKNOWN') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `suggested_response` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci,
  `summary` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci,
  `reclamation_id` bigint NOT NULL,
  `job_state` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'LEGACY',
  `reason` varchar(300) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `duration_ms` bigint DEFAULT NULL,
  `error_code` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `started_at` datetime(6) DEFAULT NULL,
  `lease_token` varchar(36) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `accepted_at` datetime(6) DEFAULT NULL,
  `suggestions` text COLLATE utf8mb4_unicode_ci,
  `generated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKo59muwpj5dph6qwa82jfj9j5d` (`reclamation_id`),
  KEY `ix_ai_jobs` (`job_state`,`id`),
  KEY `ix_ai_claim_latest` (`reclamation_id`,`id`),
  CONSTRAINT `FKo59muwpj5dph6qwa82jfj9j5d` FOREIGN KEY (`reclamation_id`) REFERENCES `reclamations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_suggestion_feedback` (
  `analysis_id` bigint NOT NULL,
  `author_id` bigint NOT NULL,
  `suggestion_index` int NOT NULL,
  `useful` tinyint(1) DEFAULT NULL,
  `action` varchar(10) DEFAULT NULL,
  `comment` varchar(500) DEFAULT NULL,
  `adapted_text` varchar(500) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`analysis_id`,`author_id`,`suggestion_index`),
  KEY `author_id` (`author_id`),
  CONSTRAINT `ai_suggestion_feedback_ibfk_1` FOREIGN KEY (`analysis_id`) REFERENCES `ai_analyses` (`id`),
  CONSTRAINT `ai_suggestion_feedback_ibfk_2` FOREIGN KEY (`author_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `app_users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `enabled` bit(1) NOT NULL,
  `full_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `role` enum('ADMIN','CLIENT','EMPLOYEE') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK4vj92ux8a2eehds1mdvmks473` (`email`),
  UNIQUE KEY `UKspsnwr241e9k9c8p5xl4k45ih` (`username`),
  UNIQUE KEY `UK9d733rfssrse9gx58v3rx28ko` (`client_id`),
  CONSTRAINT `FK7fu16ucenfl8v0brpyvec2mkm` FOREIGN KEY (`client_id`) REFERENCES `clients` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clients` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `first_name` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `last_name` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `employee_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `employee_id` bigint NOT NULL,
  `admin_id` bigint NOT NULL,
  `operation` varchar(20) NOT NULL,
  `occurred_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `employee_id` (`employee_id`),
  KEY `admin_id` (`admin_id`),
  CONSTRAINT `employee_audit_ibfk_1` FOREIGN KEY (`employee_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `employee_audit_ibfk_2` FOREIGN KEY (`admin_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `employee_profiles` (
  `user_id` bigint NOT NULL,
  `first_name` varchar(45) NOT NULL,
  `last_name` varchar(45) NOT NULL,
  `phone` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`user_id`),
  CONSTRAINT `employee_profiles_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reclamation_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `changed_at` datetime(6) NOT NULL,
  `comment` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `comment_visible_to_client` bit(1) NOT NULL,
  `new_status` enum('CLOSED','IN_PROGRESS','NEW','REJECTED','RESOLVED','WAITING') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `old_status` enum('CLOSED','IN_PROGRESS','NEW','REJECTED','RESOLVED','WAITING') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `changed_by_id` bigint NOT NULL,
  `reclamation_id` bigint NOT NULL,
  `event_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `previous_employee_id` bigint DEFAULT NULL,
  `next_employee_id` bigint DEFAULT NULL,
  `note_id` bigint DEFAULT NULL,
  `old_value` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `new_value` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_history_note` (`note_id`),
  KEY `FK249vd5a4v33fr7i35p468cgyy` (`changed_by_id`),
  KEY `FK5ljjx4obrhrwf01ot8yqt4eob` (`reclamation_id`),
  CONSTRAINT `FK249vd5a4v33fr7i35p468cgyy` FOREIGN KEY (`changed_by_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FK5ljjx4obrhrwf01ot8yqt4eob` FOREIGN KEY (`reclamation_id`) REFERENCES `reclamations` (`id`),
  CONSTRAINT `fk_history_note` FOREIGN KEY (`note_id`) REFERENCES `reclamation_notes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reclamation_notes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `author_id` bigint NOT NULL,
  `reclamation_id` bigint NOT NULL,
  `visibility` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'INTERNAL',
  PRIMARY KEY (`id`),
  KEY `FK4kou7urfvak7o6v97strsju2m` (`author_id`),
  KEY `FKloaov5o62jn1hmaiesucuh2fg` (`reclamation_id`),
  CONSTRAINT `FK4kou7urfvak7o6v97strsju2m` FOREIGN KEY (`author_id`) REFERENCES `app_users` (`id`),
  CONSTRAINT `FKloaov5o62jn1hmaiesucuh2fg` FOREIGN KEY (`reclamation_id`) REFERENCES `reclamations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reclamations` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category` enum('ABONNEMENT','AUTRE','FACTURATION','INTERNET','RECHARGE','TELEPHONE') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `priority` enum('CRITICAL','HIGH','LOW','MEDIUM') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `reference` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('CLOSED','IN_PROGRESS','NEW','REJECTED','RESOLVED','WAITING') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `subject` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `assigned_employee_id` bigint DEFAULT NULL,
  `client_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKkixwy02ebhatsit6egiyuknaj` (`reference`),
  KEY `FKry3a33bpk4vfmjie4fqq1rlf6` (`assigned_employee_id`),
  KEY `FKoja0aexp4lmhctpkg4da950oe` (`client_id`),
  CONSTRAINT `FKoja0aexp4lmhctpkg4da950oe` FOREIGN KEY (`client_id`) REFERENCES `clients` (`id`),
  CONSTRAINT `FKry3a33bpk4vfmjie4fqq1rlf6` FOREIGN KEY (`assigned_employee_id`) REFERENCES `app_users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

