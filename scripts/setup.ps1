<#
.SYNOPSIS
    Validates prerequisites and prepares local FreshBulk frontend and backend dependencies.
#>

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$FrontendDir = Join-Path $ProjectRoot "frontend"
$BackendDir = Join-Path $ProjectRoot "backend"

Write-Host "=== FreshBulk Phase 1 Setup Check ===" -ForegroundColor Green

foreach ($cmd in @("java", "node", "npm", "git")) {
    if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) {
        Write-Error "Required tool '$cmd' was not found on PATH. Please install it before continuing."
    }
}

Write-Host "Java, Node.js, npm, and Git detected." -ForegroundColor Cyan

if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
    Write-Host "Installing frontend dependencies..." -ForegroundColor Yellow
    Push-Location $FrontendDir
    try {
        npm install
        if ($LASTEXITCODE -ne 0) { throw "npm install failed." }
    } finally {
        Pop-Location
    }
} else {
    Write-Host "Frontend node_modules already present." -ForegroundColor Cyan
}

if (-not (Test-Path (Join-Path $BackendDir ".env"))) {
    Write-Host "Notice: backend\.env not found. Copy backend\.env.example to backend\.env and configure MySQL credentials before starting the backend." -ForegroundColor Yellow
}

if (-not (Test-Path (Join-Path $FrontendDir ".env"))) {
    Write-Host "Notice: frontend\.env not found. Defaults to http://localhost:8080/api/v1 (see frontend\.env.example)." -ForegroundColor Yellow
}

Write-Host "Compiling backend and running unit tests via Maven Wrapper..." -ForegroundColor Yellow
Push-Location $BackendDir
try {
    .\mvnw.cmd test
    if ($LASTEXITCODE -ne 0) { throw "Backend Maven test run failed." }
} finally {
    Pop-Location
}

Write-Host "=== Setup verification complete ===" -ForegroundColor Green
