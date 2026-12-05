# ZAQSA Hospital OS — Health Smoke Test
param([switch]$All)

$coreEndpoints = @(
    @{ Name = "API Gateway";          Url = "http://localhost:8080/health" },
    @{ Name = "Auth Service";         Url = "http://localhost:8081/actuator/health" },
    @{ Name = "Patient Service";      Url = "http://localhost:8082/actuator/health" },
    @{ Name = "Appointment Service";  Url = "http://localhost:8083/actuator/health" },
    @{ Name = "EMR Service";          Url = "http://localhost:8084/actuator/health" },
    @{ Name = "Billing Service";      Url = "http://localhost:8086/actuator/health" },
    @{ Name = "Notification Service"; Url = "http://localhost:8092/health" },
    @{ Name = "AI Service";           Url = "http://localhost:8093/health" },
    @{ Name = "Report Service";       Url = "http://localhost:8094/health" }
)

$extraEndpoints = @(
    @{ Name = "IPD Service";          Url = "http://localhost:8085/actuator/health" },
    @{ Name = "Pharmacy Service";     Url = "http://localhost:8087/actuator/health" },
    @{ Name = "Lab Service";          Url = "http://localhost:8088/actuator/health" },
    @{ Name = "Radiology Service";    Url = "http://localhost:8089/actuator/health" },
    @{ Name = "Inventory Service";    Url = "http://localhost:8190/actuator/health" },
    @{ Name = "HR Service";           Url = "http://localhost:8091/actuator/health" }
)

$endpoints = if ($All) { $coreEndpoints + $extraEndpoints } else { $coreEndpoints }

$failed = 0
foreach ($ep in $endpoints) {
    try {
        $resp = Invoke-RestMethod -Uri $ep.Url -TimeoutSec 15
        Write-Host "[OK]   $($ep.Name) ($($ep.Url))" -ForegroundColor Green
    } catch {
        Write-Host "[FAIL] $($ep.Name) ($($ep.Url)) - $($_.Exception.Message)" -ForegroundColor Red
        $failed++
    }
}

if ($failed -gt 0) {
    Write-Host "`n$failed service(s) failed health check." -ForegroundColor Yellow
    exit 1
} else {
    Write-Host "`nAll $($endpoints.Count) checked services are UP!" -ForegroundColor Green
}
