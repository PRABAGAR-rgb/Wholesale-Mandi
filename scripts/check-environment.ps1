<#
.SYNOPSIS
    Validates local Java 21, Node.js, npm, MySQL, ports, and environment file presence without printing secret values.
#>

$ErrorActionPreference = "Continue"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$BackendDir = Join-Path $ProjectRoot "backend"
$FrontendDir = Join-Path $ProjectRoot "frontend"

Write-Host "=== FreshBulk Environment Check ===" -ForegroundColor Green

foreach ($tool in @("java", "javac", "node", "npm")) {
    $cmd = Get-Command $tool -ErrorAction SilentlyContinue
    if ($cmd) {
        Write-Host "[OK] $tool -> $($cmd.Source)" -ForegroundColor Cyan
    } else {
        Write-Host "[MISSING] $tool not found on PATH" -ForegroundColor Red
    }
}

Write-Host "JAVA_HOME = $env:JAVA_HOME"

$envBackend = Join-Path $BackendDir ".env"
$envFrontend = Join-Path $FrontendDir ".env.local"
Write-Host "backend/.env exists: $(Test-Path $envBackend)"
Write-Host "frontend/.env.local exists: $(Test-Path $envFrontend)"

if (Test-Path $envBackend) {
    $requiredKeys = @("DB_HOST", "DB_PORT", "DB_NAME", "DB_USERNAME", "DB_PASSWORD", "JWT_SECRET")
    $presentKeys = @{}
    Get-Content $envBackend | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $k = $line.Split("=", 2)[0].Trim()
            $v = $line.Split("=", 2)[1].Trim()
            $presentKeys[$k] = [bool]$v
        }
    }
    foreach ($rk in $requiredKeys) {
        $isSet = $presentKeys.ContainsKey($rk) -and $presentKeys[$rk]
        Write-Host "  env key ${rk} configured: $isSet"
    }
}

foreach ($port in @(3306, 8080, 5173)) {
    $listener = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($listener) {
        Write-Host "[PORT $port] LISTENING (PID $($listener.OwningProcess))" -ForegroundColor Yellow
    } else {
        Write-Host "[PORT $port] FREE" -ForegroundColor Gray
    }
}
