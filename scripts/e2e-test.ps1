# ZAQSA Hospital OS — End-to-End API & Frontend Integration Test
# Runs through API Gateway and Frontend Nginx using parameterized URLs and credentials.
param(
    [string]$BaseUrl = $env:API_BASE_URL,
    [string]$FrontendUrl = $env:FRONTEND_URL,
    [string]$Username = $(if ($env:TEST_USERNAME) { $env:TEST_USERNAME } else { "admin" }),
    [string]$Password = $env:TEST_PASSWORD,
    [int]$TenantId = 1
)

$ErrorActionPreference = "Stop"
if (-not $BaseUrl) { throw "Set -BaseUrl or API_BASE_URL environment variable." }
if (-not $FrontendUrl) { throw "Set -FrontendUrl or FRONTEND_URL environment variable." }
if (-not $Password) { throw "Set -Password or TEST_PASSWORD environment variable." }

Write-Host "1. Logging in..." -ForegroundColor Cyan
$loginBody = @{ username = $Username; password = $Password; tenantId = $TenantId } | ConvertTo-Json
$loginResp = Invoke-RestMethod -Uri "$BaseUrl/auth/login" -Method POST -Body $loginBody -ContentType "application/json" -TimeoutSec 20
$token = $loginResp.accessToken
if (-not $token) { throw "Failed to obtain JWT accessToken" }
$headers = @{ Authorization = "Bearer $token"; "Content-Type" = "application/json" }
Write-Host "   [OK] JWT issued for user: $($loginResp.user.username)" -ForegroundColor Green

Write-Host "2. Checking Org Admin endpoints (/auth/admin/*)..." -ForegroundColor Cyan
$branches = Invoke-RestMethod -Uri "$BaseUrl/auth/admin/branches?tenantId=1" -Headers $headers -TimeoutSec 20
$depts    = Invoke-RestMethod -Uri "$BaseUrl/auth/admin/departments?branchId=1" -Headers $headers -TimeoutSec 20
$roles    = Invoke-RestMethod -Uri "$BaseUrl/auth/admin/roles?tenantId=1" -Headers $headers -TimeoutSec 20
$users    = Invoke-RestMethod -Uri "$BaseUrl/auth/admin/users?tenantId=1" -Headers $headers -TimeoutSec 20
Write-Host "   [OK] branches=$($branches.Count), departments=$($depts.Count), roles=$($roles.Count), users=$($users.totalElements)" -ForegroundColor Green

Write-Host "3. Checking Patient Search & Appointments (/patients, /slots, /appointments)..." -ForegroundColor Cyan
$patients = Invoke-RestMethod -Uri "$BaseUrl/patients/search?q=Aarav" -Headers $headers -TimeoutSec 20
$today = (Get-Date).ToString("yyyy-MM-dd")
$slots = Invoke-RestMethod -Uri "$BaseUrl/slots?doctorId=1&date=$today" -Headers $headers -TimeoutSec 20
$queue = Invoke-RestMethod -Uri "$BaseUrl/appointments/queue/1?date=$today" -Headers $headers -TimeoutSec 20
Write-Host "   [OK] patients=$($patients.totalElements), slots=$($slots.Count), queue=$($queue.Count)" -ForegroundColor Green

Write-Host "4. Creating Emergency Encounter without demographics (/emr/encounters)..." -ForegroundColor Cyan
$encBody = @{
    branchId = "1"
    departmentId = "2"
    attendingDoctorId = "00000000-0000-0000-0000-000000000001"
    encounterType = "EMERGENCY"
    chiefComplaint = "E2E smoke emergency arrival"
    triageLevel = "RED"
} | ConvertTo-Json
$enc = Invoke-RestMethod -Uri "$BaseUrl/emr/encounters" -Method POST -Headers $headers -Body $encBody -TimeoutSec 20
Write-Host "   [OK] Encounter $($enc.id) created (tempRef=$($enc.temporaryPatientRef))" -ForegroundColor Green

Write-Host "5. Running Billing lifecycle (/billing/charges -> invoices -> payments -> ledger)..." -ForegroundColor Cyan
$sysUuid = "00000000-0000-0000-0000-000000000001"
$charge = Invoke-RestMethod -Uri "$BaseUrl/billing/charges" -Method POST -Headers $headers -TimeoutSec 20 -Body (@{
    branchId=$sysUuid; encounterId=$enc.id; patientId=$sysUuid; serviceCode="CONS-GEN"; category="GENERAL"; quantity=1; postedBy=$sysUuid
} | ConvertTo-Json)
$inv = Invoke-RestMethod -Uri "$BaseUrl/billing/invoices" -Method POST -Headers $headers -TimeoutSec 20 -Body (@{
    branchId=$sysUuid; encounterId=$enc.id; patientId=$sysUuid; invoiceType="OPD"; createdBy=$sysUuid
} | ConvertTo-Json)
$pay = Invoke-RestMethod -Uri "$BaseUrl/billing/payments" -Method POST -Headers $headers -TimeoutSec 20 -Body (@{
    branchId=$sysUuid; invoiceId=$inv.id; idempotencyKey="e2e-$(Get-Date -Format 'yyyyMMddHHmmssfff')"; amount=$inv.balanceDue; paymentMethod="UPI"; receivedBy=$sysUuid
} | ConvertTo-Json)
$ledger = Invoke-RestMethod -Uri "$BaseUrl/billing/ledger" -Headers $headers -TimeoutSec 20
Write-Host "   [OK] Charge=$($charge.netAmount), Invoice=$($inv.invoiceNumber), Payment=$($pay.status), LedgerCount=$($ledger.Count)" -ForegroundColor Green

Write-Host "6. Querying Reports (/reports/bed-occupancy, revenue-summary, opd-statistics)..." -ForegroundColor Cyan
$beds = Invoke-RestMethod -Uri "$BaseUrl/reports/bed-occupancy" -Headers $headers -TimeoutSec 20
$rev  = Invoke-RestMethod -Uri "$BaseUrl/reports/revenue-summary" -Headers $headers -TimeoutSec 20
$opd  = Invoke-RestMethod -Uri "$BaseUrl/reports/opd-statistics" -Headers $headers -TimeoutSec 20
Write-Host "   [OK] Wards=$($beds.Count), RevenueRows=$($rev.Count), OpdRows=$($opd.Count)" -ForegroundColor Green

Write-Host "7. Verifying Containerized Frontend & PWA ($FrontendUrl)..." -ForegroundColor Cyan
foreach ($route in @("/", "/emr", "/hr", "/manifest.webmanifest", "/sw.js")) {
    $code = curl.exe -s -o NUL -w "%{http_code}" "$FrontendUrl$route"
    if ($code -ne "200") { throw "Expected HTTP 200 for $FrontendUrl$route, got $code" }
}
Write-Host "   [OK] Frontend SPA & PWA routes returned HTTP 200" -ForegroundColor Green

Write-Host "`nE2E smoke flow passed!" -ForegroundColor Green
