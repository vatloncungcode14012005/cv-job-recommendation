param(
    [string]$PgRoot = 'C:\Program Files\PostgreSQL\17',
    [string]$Version = '0.8.7'
)

$ErrorActionPreference = 'Stop'

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) {
    throw "Hay mo PowerShell bang quyen Administrator roi chay lai script nay."
}

if (-not (Test-Path -LiteralPath $PgRoot)) {
    throw "Khong tim thay thu muc PostgreSQL: $PgRoot"
}

$asset = "vector.v$Version-pg17.zip"
$url = "https://github.com/andreiramani/pgvector_pgsql_windows/releases/download/$Version/$asset"
$tmpRoot = Join-Path $env:TEMP "pgvector-install-$Version"
$zip = Join-Path $env:TEMP $asset

Write-Host "Dang tai $url ..."
Invoke-WebRequest -Uri $url -OutFile $zip -UseBasicParsing

if (Test-Path -LiteralPath $tmpRoot) {
    Remove-Item -LiteralPath $tmpRoot -Recurse -Force
}
Expand-Archive -LiteralPath $zip -DestinationPath $tmpRoot -Force

Write-Host "Dang copy file vao $PgRoot ..."
Copy-Item -Path (Join-Path $tmpRoot 'lib\*') -Destination (Join-Path $PgRoot 'lib') -Recurse -Force
Copy-Item -Path (Join-Path $tmpRoot 'share\extension\*') -Destination (Join-Path $PgRoot 'share\extension') -Recurse -Force
$incSrc = Join-Path $tmpRoot 'include\server\extension\vector'
$incDst = Join-Path $PgRoot 'include\server\extension\vector'
if (Test-Path -LiteralPath $incSrc) {
    New-Item -ItemType Directory -Force -Path $incDst | Out-Null
    Copy-Item -Path (Join-Path $incSrc '*') -Destination $incDst -Recurse -Force
}

Write-Host "Da cai pgvector $Version cho PostgreSQL tai $PgRoot."

$root = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $root '.env'
$dbName = 'tuyen_dung'
if (Test-Path -LiteralPath $envPath) {
    Get-Content -LiteralPath $envPath | ForEach-Object {
        if ($_ -match '^DB_NAME=') { $dbName = ($_ -split '=', 2)[1].Trim() }
    }
}

$psql = Join-Path $PgRoot 'bin\psql.exe'
$secure = Read-Host "Nhap mat khau user postgres de bat extension trong DB '$dbName'" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$adminPass = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
try {
    $env:PGPASSWORD = $adminPass
    & $psql -h localhost -p 5432 -U postgres -d $dbName -v ON_ERROR_STOP=1 -f (Join-Path $PSScriptRoot 'pgvector.sql')
}
finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}

Remove-Item -LiteralPath $zip -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath $tmpRoot -Recurse -Force -ErrorAction SilentlyContinue

Write-Host "Xong. Kiem tra bang: SELECT extname, extversion FROM pg_extension WHERE extname='vector';"
