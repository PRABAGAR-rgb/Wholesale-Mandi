<#
.SYNOPSIS
    Starts the FreshBulk Spring Boot backend server using Maven Wrapper.
    Loads environment variables from backend\.env if present and checks for port conflicts first.
#>

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$BackendDir = Join-Path $ProjectRoot "backend"
$EnvFile = Join-Path $BackendDir ".env"
$MvnwCmd = Join-Path $BackendDir "mvnw.cmd"

if (-not (Test-Path $MvnwCmd)) {
    Write-Error "Maven Wrapper not found at '$MvnwCmd'."
}

if (-not (Get-Command "java" -ErrorAction SilentlyContinue)) {
    Write-Error "Java 21 LTS was not found on PATH. Verify JAVA_HOME and PATH before starting FreshBulk."
}

if (Test-Path $EnvFile) {
    Write-Host "Loading environment variables from backend\.env..." -ForegroundColor Cyan
    Get-Content $EnvFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line.Split("=", 2)
            $key = $parts[0].Trim()
            $value = $parts[1].Trim()
            if (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'"))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            if ($key -eq "MAIL_PASSWORD" -and $value.Contains(" ")) {
                $value = $value -replace '\s+', ''
            }
            Set-Item -Path "Env:$key" -Value $value
        }
    }
} else {
    Write-Host "backend\.env not found. Using existing PowerShell environment variables." -ForegroundColor Yellow
}

$mailHostDisplay = if ($env:MAIL_HOST) { $env:MAIL_HOST } else { "smtp.gmail.com" }
$mailPortDisplay = if ($env:MAIL_PORT) { $env:MAIL_PORT } else { "587" }
Write-Host "Email service enabled: $($env:MAIL_ENABLED) ($mailHostDisplay`:$mailPortDisplay)" -ForegroundColor Cyan

if (-not $env:DB_USERNAME -or -not $env:DB_PASSWORD) {
    Write-Error "DB_USERNAME or DB_PASSWORD is not set. Copy backend\.env.example to backend\.env before starting the backend."
}

if (-not $env:JWT_SECRET -or $env:JWT_SECRET.Length -lt 32) {
    Write-Error "JWT_SECRET must be set (>= 32 characters) in backend\.env."
}

$port = if ($env:SERVER_PORT) { [int]$env:SERVER_PORT } else { 8080 }
$existingListener = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($existingListener) {
    $ownerPid = $existingListener.OwningProcess
    $procInfo = Get-CimInstance Win32_Process -Filter "ProcessId = $ownerPid" -ErrorAction SilentlyContinue
    Write-Error "Port $port is already in use by PID $ownerPid ($($procInfo.Name)). Stop the conflicting process or verify the existing instance via .\scripts\check-health.ps1."
}

Write-Host "Starting FreshBulk backend on port $port..." -ForegroundColor Green
Push-Location $BackendDir
try {
    & $MvnwCmd spring-boot:run
} finally {
    Pop-Location
}
