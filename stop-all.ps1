param(
    [switch]$Quiet,
    [switch]$StopDb
)

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$pidFile = Join-Path $root 'logs\pids.json'

function Write-Info([string]$Message) {
    if (-not $Quiet) {
        Write-Host $Message
    }
}

function Test-PortOpen {
    param(
        [string]$HostName = '127.0.0.1',
        [int]$Port,
        [int]$TimeoutMs = 800
    )
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $iar = $client.BeginConnect($HostName, $Port, $null, $null)
        if (-not $iar.AsyncWaitHandle.WaitOne($TimeoutMs)) {
            return $false
        }
        $client.EndConnect($iar)
        return $true
    }
    catch {
        return $false
    }
    finally {
        $client.Close()
    }
}

function Stop-ProcessTree {
    param([int]$ProcessId)

    Get-CimInstance Win32_Process -Filter "ParentProcessId=$ProcessId" -ErrorAction SilentlyContinue |
        ForEach-Object { Stop-ProcessTree -ProcessId ([int]$_.ProcessId) }

    Stop-Process -Id $ProcessId -Force -ErrorAction SilentlyContinue
}

if (Test-Path -LiteralPath $pidFile) {
    $saved = Get-Content -LiteralPath $pidFile -Raw | ConvertFrom-Json
    foreach ($prop in $saved.PSObject.Properties) {
        $processId = [int]$prop.Value
        if (Get-Process -Id $processId -ErrorAction SilentlyContinue) {
            Write-Info "Dung $($prop.Name) (PID $processId)..."
            Stop-ProcessTree -ProcessId $processId
        }
    }

    Start-Sleep -Seconds 2
    Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
    Write-Info 'Da dung cac tien trinh duoc khoi dong boi run-all.ps1.'
}
else {
    Write-Info 'Khong tim thay logs\pids.json. Khong co tien trinh nao de dung.'
}

if ($StopDb) {
    $pgService = Get-Service -Name 'postgresql-x64-17' -ErrorAction SilentlyContinue
    if ($pgService -and $pgService.Status -eq 'Running') {
        Write-Info "Dung PostgreSQL ($($pgService.Name))..."
        try {
            Stop-Service -Name $pgService.Name
        }
        catch {
            throw "Khong the dung PostgreSQL. Hay chay PowerShell bang Administrator. Chi tiet: $($_.Exception.Message)"
        }
    }
}

$openPorts = @(8000, 8080, 5173) | Where-Object { Test-PortOpen -Port $_ }
if ($openPorts.Count -gt 0) {
    Write-Warning "Port van con mo: $($openPorts -join ', '). Thu lai hoac kill thu cong."
}
elseif (-not $Quiet) {
    Write-Host 'Da dong cac port 8000/8080/5173.' -ForegroundColor Green
}
