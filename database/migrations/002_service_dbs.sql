-- Single unified database mode for ZAQSA Hospital OS (hospital-core).
-- All modules store their tables inside the configured primary MySQL database (zaqsa_hospital).
CREATE DATABASE IF NOT EXISTS zaqsa_hospital CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
