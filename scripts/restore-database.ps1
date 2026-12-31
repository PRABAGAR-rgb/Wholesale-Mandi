param(
    [Parameter(Mandatory = $true)]
    [string]$BackupFile,
    [string]$TargetDatabase = "freshbulk_restore_verify",
    [switch]$ConfirmOverwrite
)

$ErrorActionPreference = "Stop"
if ($TargetDatabase -eq "freshbulk_db" -and -not $ConfirmOverwrite) {
    throw "Refusing to overwrite live freshbulk_db without -ConfirmOverwrite. Test restoration into an isolated database first."
}

& "$PSScriptRoot\verify-backup.ps1" -BackupFile $BackupFile

$ProjectRoot = "D:\Whole Sale Vegetables\Arun Wholesale Mandi"
$EnvFile = Join-Path $ProjectRoot "backend\.env"
$envVars = @{}
Get-Content $EnvFile | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]*)\s*=\s*(.*)\s*$') {
        $envVars[$matches[1].Trim()] = $matches[2].Trim().Trim('"')
    }
}

$mysqlExe = (Get-Command mysql -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1)
if (-not $mysqlExe) {
    $mysqlExe = Get-ChildItem "C:\Program Files\MySQL" -Recurse -Filter "mysql.exe" -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty FullName -First 1
}
if (-not $mysqlExe) {
    throw "mysql.exe not found."
}

$cnfTemp = [System.IO.Path]::GetTempFileName()
try {
    @(
        "[client]",
        "user=$($envVars['DB_USERNAME'])",
        "password=$($envVars['DB_PASSWORD'])",
        "host=$(if ($envVars['DB_HOST']) { $envVars['DB_HOST'] } else { 'localhost' })",
        "port=$(if ($envVars['DB_PORT']) { $envVars['DB_PORT'] } else { '3306' })"
    ) | Set-Content -Path $cnfTemp -Encoding Ascii

    & $mysqlExe "--defaults-extra-file=$cnfTemp" -e "CREATE DATABASE IF NOT EXISTS ``$TargetDatabase`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to create isolated target database $TargetDatabase"
    }
    $sqlContent = (Get-Content $BackupFile -Raw) -replace "CREATE DATABASE .*freshbulk_db.*;", "" -replace "USE ``freshbulk_db``;", "USE ``$TargetDatabase``;"
    $sqlTemp = [System.IO.Path]::GetTempFileName()
    [System.IO.File]::WriteAllText($sqlTemp, $sqlContent, [System.Text.UTF8Encoding]::new($false))
    cmd /c "`"$mysqlExe`" `"--defaults-extra-file=$cnfTemp`" `"$TargetDatabase`" < `"$sqlTemp`""
    $restoreExit = $LASTEXITCODE
    Remove-Item $sqlTemp -Force -ErrorAction SilentlyContinue
    if ($restoreExit -ne 0) {
        throw "mysql restore failed with exit code $restoreExit"
    }
}
finally {
    Remove-Item $cnfTemp -Force -ErrorAction SilentlyContinue
}

Write-Host "Restored cleanly into isolated target database: $TargetDatabase"
