param(
    [string]$BackupRoot = "D:\Whole Sale Vegetables\Arun Wholesale Mandi\backups",
    [int]$RetentionDays = 30
)

$ErrorActionPreference = "Stop"
$ProjectRoot = "D:\Whole Sale Vegetables\Arun Wholesale Mandi"
$EnvFile = Join-Path $ProjectRoot "backend\.env"
if (-not (Test-Path $EnvFile)) {
    throw "backend\.env not found. Configure DB credentials before running backup."
}

$envVars = @{}
Get-Content $EnvFile | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]*)\s*=\s*(.*)\s*$') {
        $envVars[$matches[1].Trim()] = $matches[2].Trim().Trim('"')
    }
}

$dbHost = if ($envVars["DB_HOST"]) { $envVars["DB_HOST"] } else { "localhost" }
$dbPort = if ($envVars["DB_PORT"]) { $envVars["DB_PORT"] } else { "3306" }
$dbName = if ($envVars["DB_NAME"]) { $envVars["DB_NAME"] } else { "freshbulk_db" }
$dbUser = $envVars["DB_USERNAME"]
$dbPass = $envVars["DB_PASSWORD"]

$mysqldump = (Get-Command mysqldump -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1)
if (-not $mysqldump) {
    $mysqldump = Get-ChildItem "C:\Program Files\MySQL" -Recurse -Filter "mysqldump.exe" -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty FullName -First 1
}
if (-not $mysqldump) {
    throw "mysqldump.exe not found on PATH or C:\Program Files\MySQL."
}

New-Item -ItemType Directory -Force -Path $BackupRoot | Out-Null
$timestamp = (Get-Date).ToUniversalTime().ToString("yyyyMMdd-HHmmssZ")
$backupId = "freshbulk-$timestamp"
$sqlPath = Join-Path $BackupRoot "$backupId.sql"
$shaPath = "$sqlPath.sha256"
$metaPath = Join-Path $BackupRoot "$backupId.json"

$cnfTemp = [System.IO.Path]::GetTempFileName()
try {
    @(
        "[client]",
        "user=$dbUser",
        "password=$dbPass",
        "host=$dbHost",
        "port=$dbPort"
    ) | Set-Content -Path $cnfTemp -Encoding Ascii

    & $mysqldump "--defaults-extra-file=$cnfTemp" --single-transaction --routines --triggers --databases $dbName --result-file="$sqlPath"
    if ($LASTEXITCODE -ne 0) {
        throw "mysqldump failed with exit code $LASTEXITCODE"
    }
}
finally {
    Remove-Item $cnfTemp -Force -ErrorAction SilentlyContinue
}

$hash = (Get-FileHash -Path $sqlPath -Algorithm SHA256).Hash
"$hash  $backupId.sql" | Set-Content -Path $shaPath -Encoding UTF8
$sizeBytes = (Get-Item $sqlPath).Length

$meta = @{
    backupId = $backupId
    database = $dbName
    createdAtUtc = (Get-Date).ToUniversalTime().ToString("o")
    file = $sqlPath
    sizeBytes = $sizeBytes
    sha256 = $hash
    status = "VERIFIED_CREATED"
} | ConvertTo-Json
$meta | Set-Content -Path $metaPath -Encoding UTF8

# Retention cleanup
Get-ChildItem $BackupRoot -Filter "freshbulk-*.sql*" | Where-Object {
    $_.LastWriteTimeUtc -lt (Get-Date).ToUniversalTime().AddDays(-$RetentionDays)
} | Remove-Item -Force -ErrorAction SilentlyContinue

Write-Host "Backup completed cleanly: $sqlPath ($sizeBytes bytes, SHA256: $hash)"
