param(
    [Parameter(Mandatory = $true)]
    [string]$BackupFile
)

$ErrorActionPreference = "Stop"
if (-not (Test-Path $BackupFile)) {
    throw "Backup file not found: $BackupFile"
}

$size = (Get-Item $BackupFile).Length
if ($size -lt 512) {
    throw "Backup file appears empty or truncated ($size bytes)."
}

$shaFile = "$BackupFile.sha256"
if (Test-Path $shaFile) {
    $expectedHash = ((Get-Content $shaFile -Raw).Trim() -split '\s+')[0]
    $actualHash = (Get-FileHash -Path $BackupFile -Algorithm SHA256).Hash
    if ($expectedHash -ne $actualHash) {
        throw "SHA-256 checksum mismatch! Expected $expectedHash, got $actualHash"
    }
    Write-Host "Checksum verification passed: $actualHash"
}

$tail = (Get-Content $BackupFile -Tail 10) -join "`n"
if ($tail -notmatch "Dump completed") {
    throw "Backup tail does not contain MySQL 'Dump completed' marker."
}

Write-Host "Backup integrity verified cleanly: $BackupFile ($size bytes)"
