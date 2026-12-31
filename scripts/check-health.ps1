<#
.SYNOPSIS
    Verifies FreshBulk backend health and Phase 4 public read-only endpoints.
#>

$ErrorActionPreference = "Stop"
$BaseUrl = if ($env:VITE_API_BASE_URL) { $env:VITE_API_BASE_URL.TrimEnd("/") } else { "http://localhost:8080/api/v1" }

$endpoints = @(
    "/health",
    "/categories",
    "/products",
    "/products/featured",
    "/prices/today"
)

foreach ($ep in $endpoints) {
    $url = "$BaseUrl$ep"
    try {
        $res = Invoke-RestMethod -Uri $url -TimeoutSec 5
        Write-Host "[OK] $url -> success=$($res.success) message='$($res.message)'" -ForegroundColor Green
    } catch {
        Write-Host "[FAIL] $url -> $($_.Exception.Message)" -ForegroundColor Red
        exit 1
    }
}
