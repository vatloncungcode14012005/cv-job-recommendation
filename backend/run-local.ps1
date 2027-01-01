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

if ([string]::IsNullOrEmpty($env:MAVEN_OPTS)) {
    $env:MAVEN_OPTS = '-Xms64m -Xmx256m -XX:TieredStopAtLevel=1'
}
$jvmArgs = if ([string]::IsNullOrEmpty($env:BACKEND_JVM_OPTS)) { '-Xms128m -Xmx512m -XX:MaxMetaspaceSize=256m' } else { $env:BACKEND_JVM_OPTS }

Write-Host "Dang chay backend voi DB_URL=$env:DB_URL ..."
& (Join-Path $PSScriptRoot 'mvnw.cmd') spring-boot:run "-Dspring-boot.run.jvmArguments=$jvmArgs"
