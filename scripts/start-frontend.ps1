<#
.SYNOPSIS
    Starts the FreshBulk React + Vite frontend development server on port 5173.
#>

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$FrontendDir = Join-Path $ProjectRoot "frontend"

if (-not (Get-Command "npm" -ErrorAction SilentlyContinue)) {
    Write-Error "npm was not found on PATH. Install Node.js LTS and reopen PowerShell."
}

if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
    Write-Error "Frontend dependencies are not installed. Run 'npm install' inside 'frontend' or run '.\scripts\setup.ps1' first."
}

$existingListener = Get-NetTCPConnection -LocalPort 5173 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($existingListener) {
    $ownerPid = $existingListener.OwningProcess
    $procInfo = Get-CimInstance Win32_Process -Filter "ProcessId = $ownerPid" -ErrorAction SilentlyContinue
    Write-Error "Port 5173 is already in use by PID $ownerPid ($($procInfo.Name)). Reuse http://localhost:5173 or stop that instance first."
}

Write-Host "Starting FreshBulk frontend on http://localhost:5173 ..." -ForegroundColor Green
Push-Location $FrontendDir
try {
    npm run dev
} finally {
    Pop-Location
}
