$ErrorActionPreference = "SilentlyContinue"
foreach ($port in @(8080, 5173)) {
    Get-NetTCPConnection -LocalPort $port -State Listen | ForEach-Object {
        $proc = Get-Process -Id $_.OwningProcess -ErrorAction SilentlyContinue
        if ($proc -and ($proc.ProcessName -in @("java", "node")) -and ($proc.MainWindowTitle -match "FreshBulk" -or (Get-CimInstance Win32_Process -Filter "ProcessId=$($proc.Id)").CommandLine -match "Arun Wholesale Mandi|freshbulk|vite")) {
            Write-Host "Stopping FreshBulk process PID $($proc.Id) ($($proc.ProcessName)) on port $port..."
            Stop-Process -Id $proc.Id -Force
        }
    }
}
Write-Host "FreshBulk project stop check completed."
