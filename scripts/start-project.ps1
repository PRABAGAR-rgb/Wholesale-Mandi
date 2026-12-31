$ErrorActionPreference = "Stop"
$Root = "D:\Whole Sale Vegetables\Arun Wholesale Mandi"
Write-Host "Checking FreshBulk environment..."
& "$Root\check-environment.ps1"

$port8080 = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
if ($port8080) {
    Write-Host "Port 8080 already listening; checking health..."
    Invoke-RestMethod http://localhost:8080/api/v1/health | Out-Null
    Write-Host "FreshBulk backend already healthy on port 8080."
} else {
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$Root'; .\scripts\start-backend.ps1"
}

$port5173 = Get-NetTCPConnection -LocalPort 5173 -State Listen -ErrorAction SilentlyContinue
if (-not $port5173) {
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$Root'; .\scripts\start-frontend.ps1"
} else {
    Write-Host "FreshBulk frontend already listening on port 5173."
}
