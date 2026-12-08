$ErrorActionPreference = 'Stop'

$uvicorn = Join-Path $PSScriptRoot '.venv\Scripts\uvicorn.exe'
if (-not (Test-Path -LiteralPath $uvicorn)) {
    throw "Chua co .venv. Hay chay: python -m venv .venv; .\.venv\Scripts\python.exe -m pip install -r requirements.txt"
}

& $uvicorn app.main:app --reload --host 127.0.0.1 --port 8000
