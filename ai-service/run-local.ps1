$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $root '.env'
if (Test-Path -LiteralPath $envPath) {
    Get-Content -LiteralPath $envPath | ForEach-Object {
        if ($_ -match '^\s*#' -or $_ -notmatch '=') { return }
        $key, $value = $_ -split '=', 2
        $name = $key.Trim()
        if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($name, 'Process'))) {
            [Environment]::SetEnvironmentVariable($name, $value.Trim(), 'Process')
        }
    }
}

$uvicorn = Join-Path $PSScriptRoot '.venv\Scripts\uvicorn.exe'
if (-not (Test-Path -LiteralPath $uvicorn)) {
    throw "Chua co .venv. Hay chay: python -m venv .venv; .\.venv\Scripts\python.exe -m pip install -r requirements.txt"
}

& $uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
