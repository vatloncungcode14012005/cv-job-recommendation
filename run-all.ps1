param(
    [int]$HealthTimeoutSec = 120
)

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$logDir = Join-Path $root 'logs'
$pidFile = Join-Path $logDir 'pids.json'
$envFile = Join-Path $root '.env'
$backendDir = Join-Path $root 'backend'
$aiDir = Join-Path $root 'ai-service'
$webDir = Join-Path $root 'frontend'

function Write-Step([string]$Message) {
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Write-Ok([string]$Message) {
    Write-Host "[OK] $Message" -ForegroundColor Green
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

function Wait-Port {
    param(
        [int]$Port,
        [int]$TimeoutSec = 30
    )
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-PortOpen -Port $Port) {
            return
        }
        Start-Sleep -Seconds 1
    }
    throw "Port $Port khong mo sau $TimeoutSec giay."
}

function Wait-Http {
    param(
        [string]$Name,
        [string]$Url,
        [int]$TimeoutSec = 120
    )
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-WebRequest -UseBasicParsing -Uri $Url -TimeoutSec 10
            if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 400) {
                return
            }
        }
        catch {
        }
        Start-Sleep -Seconds 2
    }
    throw "$Name khong phan hoi tai $Url sau $TimeoutSec giay. Xem log trong $logDir."
}

function Save-Pids {
    if ($script:pids.Count -eq 0) {
        return
    }
    $script:pids | ConvertTo-Json | Set-Content -LiteralPath $pidFile -Encoding UTF8
}

function Start-ServiceProcess {
    param(
        [string]$Name,
        [string]$Command,
        [string]$WorkingDirectory
    )

    Write-Step "Khoi dong $Name..."
    $stdout = Join-Path $logDir "$Name.out.log"
    $stderr = Join-Path $logDir "$Name.err.log"
    $wrapped = "$Command > `"$stdout`" 2> `"$stderr`""

    $process = Start-Process -FilePath 'cmd.exe' `
        -ArgumentList @('/c', $wrapped) `
        -WorkingDirectory $WorkingDirectory `
        -WindowStyle Hidden `
        -PassThru

    $script:pids[$Name] = [int]$process.Id
    Save-Pids
}

function Stop-StartedProcesses {
    try {
        $stopScript = Join-Path $root 'stop-all.ps1'
        if (Test-Path -LiteralPath $stopScript) {
            & $stopScript -Quiet
        }
    }
    catch {
    }
}

# ---------------------------------------------------------------------------
# Kiem tra dieu kien tien quyet
# ---------------------------------------------------------------------------
if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Khong tim thay .env. Hay chay: Copy-Item .env.example .env"
}

$requiredPaths = @(
    (Join-Path $aiDir '.venv\Scripts\uvicorn.exe'),
    (Join-Path $backendDir 'mvnw.cmd'),
    (Join-Path $webDir 'node_modules')
)

foreach ($path in $requiredPaths) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "Thieu '$path'. Xem docs/04-van-hanh/runbook-local.md de cai dat."
    }
}

$pgService = Get-Service -Name 'postgresql-x64-17' -ErrorAction SilentlyContinue
if (-not $pgService) {
    $pgService = Get-Service -Name '*postgres*' -ErrorAction SilentlyContinue | Select-Object -First 1
}
if (-not $pgService) {
    throw "Khong tim thay service PostgreSQL. Hay cai PostgreSQL 17 local truoc."
}

# ---------------------------------------------------------------------------
# Nap bien moi truong tu .env
# ---------------------------------------------------------------------------
Get-Content -LiteralPath $envFile | ForEach-Object {
    if ($_ -match '^\s*#' -or $_ -notmatch '=') {
        return
    }
    $key, $value = $_ -split '=', 2
    $name = $key.Trim()
    if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($name, 'Process'))) {
        [Environment]::SetEnvironmentVariable($name, $value.Trim(), 'Process')
    }
}

# ---------------------------------------------------------------------------
# Kiem tra port va khoi dong PostgreSQL
# ---------------------------------------------------------------------------
$busyPorts = @(8000, 8080, 5173) | Where-Object { Test-PortOpen -Port $_ }
if ($busyPorts.Count -gt 0) {
    throw "Port dang ban: $($busyPorts -join ', '). Hay chay .\stop-all.ps1 hoac tat tien trinh dang dung port."
}

if ($pgService.Status -ne 'Running') {
    Write-Step "Khoi dong PostgreSQL ($($pgService.Name))..."
    try {
        Start-Service -Name $pgService.Name
    }
    catch {
        throw "Khong the khoi dong PostgreSQL. Hay chay PowerShell bang Administrator. Chi tiet: $($_.Exception.Message)"
    }
}
Wait-Port -Port 5432 -TimeoutSec 30
Write-Ok 'PostgreSQL (5432) san sang'

New-Item -ItemType Directory -Force -Path $logDir | Out-Null
Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
$script:pids = @{}

# ---------------------------------------------------------------------------
# Khoi dong AI service, backend, frontend
# ---------------------------------------------------------------------------
try {
    Start-ServiceProcess `
        -Name 'ai' `
        -Command "powershell.exe -NoProfile -ExecutionPolicy Bypass -File `"$(Join-Path $aiDir 'run-local.ps1')`"" `
        -WorkingDirectory $aiDir

    Start-ServiceProcess `
        -Name 'api' `
        -Command "powershell.exe -NoProfile -ExecutionPolicy Bypass -File `"$(Join-Path $backendDir 'run-local.ps1')`"" `
        -WorkingDirectory $backendDir

    Start-ServiceProcess `
        -Name 'web' `
        -Command 'npm run dev' `
        -WorkingDirectory $webDir

    Write-Step 'Cho cac dich vu san sang...'
    Wait-Http -Name 'AI service' -Url 'http://localhost:8000/health' -TimeoutSec $HealthTimeoutSec
    Write-Ok 'AI service: http://localhost:8000/health'

    Wait-Http -Name 'Backend API' -Url 'http://localhost:8080/actuator/health' -TimeoutSec $HealthTimeoutSec
    Write-Ok 'Backend API: http://localhost:8080/actuator/health'

    Wait-Http -Name 'Frontend' -Url 'http://localhost:5173/' -TimeoutSec $HealthTimeoutSec
    Write-Ok 'Frontend: http://localhost:5173/'

    Write-Host ''
    Write-Host 'Tat ca dich vu da san sang.' -ForegroundColor Green
    Write-Host "Log: $logDir"
    Write-Host 'Dung: .\stop-all.ps1'
}
catch {
    Write-Host "[FAIL] $($_.Exception.Message)" -ForegroundColor Red
    Stop-StartedProcesses
    throw
}
