param(
    [string]$TargetTag = "previous"
)

$ErrorActionPreference = "Stop"

Write-Host "=== PayLink Rollback to paylink-app:$TargetTag ===" -ForegroundColor Yellow

docker image inspect "paylink-app:$TargetTag" *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Error "Rollback image paylink-app:$TargetTag does not exist locally. Available tags:"
    docker images paylink-app
    exit 1
}

$env:APP_IMAGE_TAG = $TargetTag
docker compose up -d --no-build app
if ($LASTEXITCODE -ne 0) { throw "Rollback container restart failed" }

for ($i = 1; $i -le 20; $i++) {
    try {
        $resp = Invoke-RestMethod -Uri "http://localhost:8080/health" -TimeoutSec 3
        if ($resp.status -eq "UP") {
            Write-Host "Rollback verified: paylink-app:$TargetTag is UP and healthy." -ForegroundColor Green
            docker compose ps app
            exit 0
        }
    } catch {
        Start-Sleep -Seconds 2
    }
}

Write-Error "Rollback container failed to become healthy within timeout."
exit 1