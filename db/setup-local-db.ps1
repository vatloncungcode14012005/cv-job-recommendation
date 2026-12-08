param(
    [string]$PgBin = 'C:\Program Files\PostgreSQL\17\bin',
    [string]$PgHost = 'localhost',
    [int]$PgPort = 5432,
    [string]$PgAdminUser = 'postgres'
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $root '.env'
if (-not (Test-Path -LiteralPath $envPath)) {
    throw "Khong tim thay file .env. Hay chay: Copy-Item .env.example .env"
}

$cfg = @{}
Get-Content -LiteralPath $envPath | ForEach-Object {
    if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
    $key, $value = $_ -split '=', 2
    $cfg[$key.Trim()] = $value.Trim()
}

$dbName = $cfg['DB_NAME']
$dbUser = $cfg['DB_USER']
$dbPass = $cfg['DB_PASSWORD']
if (-not $dbName -or -not $dbUser -or -not $dbPass) {
    throw "Thieu DB_NAME hoac DB_USER/DB_PASSWORD trong .env"
}

$psql = Join-Path $PgBin 'psql.exe'
if (-not (Test-Path -LiteralPath $psql)) {
    throw "Khong tim thay psql.exe tai: $psql"
}

$secure = Read-Host "Nhap mat khau cua user '$PgAdminUser'" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$adminPass = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
$dbPassSql = $dbPass -replace "'", "''"

try {
    $env:PGPASSWORD = $adminPass
    $conn = @('-h', $PgHost, '-p', "$PgPort", '-U', $PgAdminUser, '-d', 'postgres', '-v', 'ON_ERROR_STOP=1')

    $roleExists = "$(& $psql @conn -tAc "SELECT 1 FROM pg_roles WHERE rolname = '$dbUser'")"
    if ($roleExists -notmatch '1') {
        & $psql @conn -c "CREATE ROLE ""$dbUser"" LOGIN PASSWORD '$dbPassSql';"
    }
    else {
        & $psql @conn -c "ALTER ROLE ""$dbUser"" WITH LOGIN PASSWORD '$dbPassSql';"
    }

    $dbExists = "$(& $psql @conn -tAc "SELECT 1 FROM pg_database WHERE datname = '$dbName'")"
    if ($dbExists -notmatch '1') {
        & $psql @conn -c "CREATE DATABASE ""$dbName"" OWNER ""$dbUser"";"
    }

    Write-Host "OK: role '$dbUser' va database '$dbName' san sang tren ${PgHost}:${PgPort}."
}
finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
