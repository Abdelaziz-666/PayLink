param(
    [string]$ReleaseTag = (git rev-parse --short HEAD)
)

$ErrorActionPreference = "Stop"

Write-Host "=== PayLink Local Deployment (Release: $ReleaseTag) ===" -ForegroundColor Cyan

# 1. Preserve current known-good image for instant rollback
docker image inspect paylink-app:latest *> $null
if ($LASTEXITCODE -eq 0) {
    Write-Host "[1/4] Tagging existing paylink-app:latest -> paylink-app:previous"
    docker tag paylink-app:latest paylink-app:previous
} else {
    Write-Host "[1/4] No prior paylink-app:latest found (first deploy)."
}

# 2. Build and deploy full 6-container stack
Write-Host "[2/4] Building and starting Docker Compose stack..."
$env:APP_IMAGE_TAG = "latest"
docker compose up -d --build
if ($LASTEXITCODE -ne 0) { throw "docker compose up failed" }

docker tag paylink-app:latest "paylink-app:$ReleaseTag"

# 3. Health check loop
Write-Host "[3/4] Running post-deploy health checks..."
$healthy = $false
for ($i = 1; $i -le 30; $i++) {
    try {
        $resp = Invoke-RestMethod -Uri "http://localhost:8080/health" -TimeoutSec 3
        if ($resp.status -eq "UP") {
            Write-Host "  Backend /health UP on attempt $i ($($resp.service))" -ForegroundColor Green
            $healthy = $true
            break
        }
    } catch {
        Start-Sleep -Seconds 2
    }
}

if (-not $healthy) {
    Write-Host "Health check FAILED! Triggering automatic rollback..." -ForegroundColor Red
    & "$PSScriptRoot\rollback-local.ps1"
    exit 1
}

# 4. Verify OpenAPI & RabbitMQ
$openapi = Invoke-RestMethod -Uri "http://localhost:8080/v3/api-docs" -TimeoutSec 5
if (-not $openapi.openapi) { throw "OpenAPI spec check failed" }
docker exec paylink-rabbitmq rabbitmq-diagnostics -q ping | Out-Null
if ($LASTEXITCODE -ne 0) { throw "RabbitMQ health check failed" }

Write-Host "[4/4] Deployment succeeded! Active containers:" -ForegroundColor Green
docker compose ps