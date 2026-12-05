-- Create per-service databases for UUID-based microservices
CREATE DATABASE IF NOT EXISTS zaqsa_patients     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS zaqsa_appointments CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS zaqsa_billing      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS zaqsa_emr          CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS zaqsa_ipd          CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

GRANT ALL PRIVILEGES ON zaqsa_patients.*     TO 'zaqsa'@'%';
GRANT ALL PRIVILEGES ON zaqsa_appointments.* TO 'zaqsa'@'%';
GRANT ALL PRIVILEGES ON zaqsa_billing.*      TO 'zaqsa'@'%';
GRANT ALL PRIVILEGES ON zaqsa_emr.*          TO 'zaqsa'@'%';
GRANT ALL PRIVILEGES ON zaqsa_ipd.*          TO 'zaqsa'@'%';
FLUSH PRIVILEGES;
