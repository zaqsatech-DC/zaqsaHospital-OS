# ZAQSA Hospital OS — Idempotent Development & Clinical Demo Data Seed Script
# Safe to run repeatedly after containers boot (and after optional ipd-service first boot).
param(
    [string]$MysqlContainer = "zaqsa-mysql",
    [string]$MysqlUser = $(if ($env:MYSQL_USER) { $env:MYSQL_USER } else { "zaqsa" }),
    [string]$MysqlPassword = $env:MYSQL_PASSWORD
)

if (-not $MysqlPassword) { throw "Set -MysqlPassword or MYSQL_PASSWORD environment variable." }

$ErrorActionPreference = "Stop"

function Invoke-Mysql {
    param(
        [string]$Database = "",
        [string]$Sql
    )
    $argsList = @("exec", "-e", "MYSQL_PWD=$MysqlPassword", "-i", $MysqlContainer, "mysql", "-N", "-B", "-u", $MysqlUser)
    if ($Database) { $argsList += $Database }
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $output = $Sql | & docker @argsList 2>&1
    $exitCode = $LASTEXITCODE
    $ErrorActionPreference = $prevPref
    if ($exitCode -ne 0) {
        throw "MySQL command failed ($Database): $($output -join "`n")"
    }
    return $output
}

function Test-TableExists {
    param([string]$Schema, [string]$Table)
    $cnt = Invoke-Mysql -Sql "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='$Schema' AND TABLE_NAME='$Table';"
    return ([int]($cnt | Select-Object -First 1)) -gt 0
}

function Test-ColumnExists {
    param([string]$Schema, [string]$Table, [string]$Column)
    $cnt = Invoke-Mysql -Sql "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA='$Schema' AND TABLE_NAME='$Table' AND COLUMN_NAME='$Column';"
    return ([int]($cnt | Select-Object -First 1)) -gt 0
}

function Get-ColumnType {
    param([string]$Schema, [string]$Table, [string]$Column)
    $t = Invoke-Mysql -Sql "SELECT COLUMN_TYPE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA='$Schema' AND TABLE_NAME='$Table' AND COLUMN_NAME='$Column';"
    return ($t | Select-Object -First 1)
}

Write-Host "=== ZAQSA Hospital OS — Idempotent Dev Data Seeder ===" -ForegroundColor Cyan

# 1. Legacy/shared zaqsa_db.patients & zaqsa_db.encounters (required by Lab & Radiology FKs)
if (Test-TableExists "zaqsa_db" "patients") {
    Invoke-Mysql -Database "zaqsa_db" -Sql @"
INSERT IGNORE INTO patients (
    id, uuid, tenant_id, uhid, first_name, last_name, date_of_birth,
    gender, primary_phone, email, registration_branch
) VALUES (
    1, 'f2d48a79-90de-4fa1-9397-b29d3bb241c1', 1, 'MUM2026000001',
    'Aarav', 'Sharma', '1992-05-14', 'MALE', '+919876500001',
    'aarav.sharma@example.com', 1
);
"@ | Out-Null
    Write-Host "[OK]   zaqsa_db.patients verified (id=1 / MUM2026000001)" -ForegroundColor Green
} else {
    Write-Host "[SKIP] zaqsa_db.patients table not found" -ForegroundColor Yellow
}

if (Test-TableExists "zaqsa_db" "encounters") {
    $hasOpenedAt = Test-ColumnExists "zaqsa_db" "encounters" "opened_at"
    $docColType = Get-ColumnType "zaqsa_db" "encounters" "attending_doctor_id"
    if ($hasOpenedAt -and ($docColType -like "binary*")) {
        Invoke-Mysql -Database "zaqsa_db" -Sql @"
INSERT IGNORE INTO encounters (
    id, uuid, tenant_id, branch_id, patient_id, encounter_type, status,
    department_id, attending_doctor_id, visit_number, chief_complaint, opened_at
) VALUES (
    1, '05e4c2f1-a497-4205-8d08-5a84ed12d6a4', 1, 1, 1, 'OPD', 'OPEN',
    '1', UUID_TO_BIN('00000000-0000-0000-0000-000000000001'),
    'OPD-2026-0001', 'Routine OPD follow-up', NOW(6)
);
"@ | Out-Null
    } else {
        Invoke-Mysql -Database "zaqsa_db" -Sql @"
INSERT IGNORE INTO encounters (
    id, uuid, tenant_id, branch_id, patient_id, encounter_type, status,
    department_id, attending_doctor_id, visit_number, chief_complaint
) VALUES (
    1, '05e4c2f1-a497-4205-8d08-5a84ed12d6a4', 1, 1, 1, 'OPD', 'OPEN',
    1, 1, 'OPD-2026-0001', 'Routine OPD follow-up'
);
"@ | Out-Null
    }
    Write-Host "[OK]   zaqsa_db.encounters verified (id=1 / OPD-2026-0001)" -ForegroundColor Green
} else {
    Write-Host "[SKIP] zaqsa_db.encounters table not found" -ForegroundColor Yellow
}

# 2. zaqsa_patients.patients (patient-service UUID registry)
if (Test-TableExists "zaqsa_patients" "patients") {
    $patIdType = Get-ColumnType "zaqsa_patients" "patients" "id"
    if ($patIdType -like "varchar*") {
        Invoke-Mysql -Database "zaqsa_patients" -Sql @"
INSERT IGNORE INTO patients (
    id, tenant_id, branch_id, uhid, first_name, last_name, date_of_birth,
    gender, phone, email, city, state, country, status, is_deceased, is_vip,
    created_at, updated_at, version
) VALUES (
    'f2d48a79-90de-4fa1-9397-b29d3bb241c1', '1', '1', 'MUM2026000001',
    'Aarav', 'Sharma', '1992-05-14', 'MALE', '+919876500001',
    'aarav.sharma@example.com', 'Mumbai', 'Maharashtra', 'India',
    'ACTIVE', b'0', b'0', NOW(6), NOW(6), 0
);
"@ | Out-Null
        Write-Host "[OK]   zaqsa_patients.patients verified (f2d48a79-90de-4fa1-9397-b29d3bb241c1)" -ForegroundColor Green
    } else {
        Write-Host "[WARN] zaqsa_patients.patients.id is '$patIdType' (expected varchar(36)); skipping patient insert" -ForegroundColor Yellow
    }
} else {
    Write-Host "[SKIP] zaqsa_patients.patients not yet created (start patient-service first)" -ForegroundColor Yellow
}

# 3. zaqsa_emr.encounters (emr-service UUID encounters)
if (Test-TableExists "zaqsa_emr" "encounters") {
    Invoke-Mysql -Database "zaqsa_emr" -Sql @"
INSERT IGNORE INTO encounters (
    id, tenant_id, branch_id, patient_id, encounter_type, status,
    department_id, attending_doctor_id, chief_complaint,
    opened_at, created_at, updated_at
) VALUES (
    UUID_TO_BIN('05e4c2f1-a497-4205-8d08-5a84ed12d6a4'), '1', '1',
    UUID_TO_BIN('f2d48a79-90de-4fa1-9397-b29d3bb241c1'),
    'OPD', 'OPEN', '1',
    UUID_TO_BIN('00000000-0000-0000-0000-000000000001'),
    'Routine OPD follow-up', NOW(6), NOW(6), NOW(6)
);
"@ | Out-Null
    Write-Host "[OK]   zaqsa_emr.encounters verified (05e4c2f1-a497-4205-8d08-5a84ed12d6a4)" -ForegroundColor Green
} else {
    Write-Host "[SKIP] zaqsa_emr.encounters not yet created (start emr-service first)" -ForegroundColor Yellow
}

# 4. zaqsa_ipd.wards & zaqsa_ipd.beds (ipd-service UUID wards & beds)
if ((Test-TableExists "zaqsa_ipd" "wards") -and (Test-TableExists "zaqsa_ipd" "beds")) {
    Invoke-Mysql -Database "zaqsa_ipd" -Sql @"
SET @w1 = UUID_TO_BIN('11111111-1111-1111-1111-111111111101');
SET @w2 = UUID_TO_BIN('11111111-1111-1111-1111-111111111102');
INSERT IGNORE INTO wards (
    id, branch_id, building, created_at, department_id, floor,
    is_active, name, tenant_id, total_capacity, updated_at, ward_code, ward_type
) VALUES
    (@w1, '1', 'Main Block', NOW(6), '3', '2nd Floor', b'1', 'Male General Ward', '1', 3, NOW(6), 'MGW', 'GENERAL'),
    (@w2, '1', 'Main Block', NOW(6), '4', '3rd Floor', b'1', 'Medical ICU',       '1', 2, NOW(6), 'MICU', 'ICU');

INSERT IGNORE INTO beds (
    id, bed_number, bed_type, branch_id, created_at, daily_rate,
    has_monitor, has_oxygen, has_ventilator, is_active, is_isolation,
    room_number, status, tenant_id, updated_at, version, ward_id
) VALUES
    (UUID_TO_BIN('22222222-2222-2222-2222-222222222101'), 'MGW-101', 'GENERAL', '1', NOW(6), 1500.00, b'0', b'1', b'0', b'1', b'0', '201', 'AVAILABLE', '1', NOW(6), 0, @w1),
    (UUID_TO_BIN('22222222-2222-2222-2222-222222222102'), 'MGW-102', 'GENERAL', '1', NOW(6), 1500.00, b'0', b'1', b'0', b'1', b'0', '201', 'AVAILABLE', '1', NOW(6), 0, @w1),
    (UUID_TO_BIN('22222222-2222-2222-2222-222222222103'), 'MGW-103', 'GENERAL', '1', NOW(6), 1500.00, b'0', b'1', b'0', b'1', b'0', '202', 'AVAILABLE', '1', NOW(6), 0, @w1),
    (UUID_TO_BIN('22222222-2222-2222-2222-222222222201'), 'MICU-01', 'ICU',     '1', NOW(6), 6500.00, b'1', b'1', b'1', b'1', b'0', '301', 'AVAILABLE', '1', NOW(6), 0, @w2),
    (UUID_TO_BIN('22222222-2222-2222-2222-222222222202'), 'MICU-02', 'ICU',     '1', NOW(6), 6500.00, b'1', b'1', b'1', b'1', b'0', '301', 'AVAILABLE', '1', NOW(6), 0, @w2);
"@ | Out-Null
    Write-Host "[OK]   zaqsa_ipd.wards (2) and beds (5) verified" -ForegroundColor Green
} else {
    Write-Host "[SKIP] zaqsa_ipd.wards/beds not yet created (start ipd-service first)" -ForegroundColor Yellow
}

Write-Host "`nDev seed verification complete!" -ForegroundColor Cyan
