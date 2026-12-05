param(
  [string[]]$Profiles = @()
)
# Lean startup for ZAQSA Hospital OS (never boots 20 microservices at once unless explicitly requested).
# Default: starts core infra (MySQL, Redis, RabbitMQ, MinIO), auth, gateway, frontend, patient, appointment, emr, report (~1.1 GiB total).
# Optional profiles: -Profiles finance | clinical-extended | erp | ai | notifications | full
$ErrorActionPreference = "Continue"
Set-Location $PSScriptRoot

function Wait-JavaReady($containers, $timeoutSec = 120) {
  $dl = (Get-Date).AddSeconds($timeoutSec)
  while ((Get-Date) -lt $dl) {
    $allDone = $true
    foreach ($c in $containers) {
      $hit = docker logs --since 5m $c 2>&1 | Select-String "Started .*Application"
      if (-not $hit) { $allDone = $false; break }
    }
    if ($allDone) { return $true }
    Start-Sleep -Seconds 3
  }
  return $false
}

Write-Host "[1/3] Starting infra (MySQL, Redis, RabbitMQ, MinIO)..." -ForegroundColor Cyan
docker compose up -d mysql redis rabbitmq minio
for ($i = 0; $i -lt 45; $i++) {
  if ((docker inspect --format "{{.State.Health.Status}}" zaqsa-mysql 2>$null) -eq "healthy") { break }
  Start-Sleep -Seconds 2
}

Write-Host "[2/3] Starting auth-service, api-gateway, frontend, report-service..." -ForegroundColor Cyan
docker compose up -d auth-service api-gateway frontend report-service
Wait-JavaReady @("zaqsa-auth-service") 120 | Out-Null

Write-Host "[3/3] Starting core clinical modules (patient, appointment, emr)..." -ForegroundColor Cyan
docker compose up -d patient-service appointment-service emr-service
Wait-JavaReady @("zaqsa-patient-service", "zaqsa-appointment-service", "zaqsa-emr-service") 120 | Out-Null

foreach ($p in $Profiles) {
  Write-Host "[Profile: $p] Starting optional module(s)..." -ForegroundColor Yellow
  docker compose --profile $p up -d
}

docker ps --format "table {{.Names}}`t{{.Status}}"
