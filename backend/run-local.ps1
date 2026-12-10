$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $root '.env'
if (-not (Test-Path -LiteralPath $envPath)) {
    throw "Khong tim thay .env. Hay chay: Copy-Item .env.example .env"
}

Get-Content -LiteralPath $envPath | ForEach-Object {
    if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
    $key, $value = $_ -split '=', 2
    $name = $key.Trim()
    if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($name, 'Process'))) {
        [Environment]::SetEnvironmentVariable($name, $value.Trim(), 'Process')
    }
}

Write-Host "Dang chay backend voi DB_URL=$env:DB_URL ..."
& (Join-Path $PSScriptRoot 'mvnw.cmd') spring-boot:run
