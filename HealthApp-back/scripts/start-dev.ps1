\xef\xbb\xbf# Запуск backend без Docker (режим разработки, база SQLite).
# Использование: powershell -ExecutionPolicy Bypass -File .\scripts\start-dev.ps1
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..\backend")

if (-not (Get-Command python -ErrorAction SilentlyContinue)) {
    Write-Host "Python не найден. Установите Python 3.12 с python.org (галочка Add python.exe to PATH)." -ForegroundColor Red
    exit 1
}

if (-not (Test-Path ".venv")) {
    Write-Host "Создаю виртуальное окружение .venv ..."
    python -m venv .venv
}
& .\.venv\Scripts\Activate.ps1

Write-Host "Устанавливаю зависимости (в первый раз это занимает несколько минут) ..."
python -m pip install --upgrade pip | Out-Null
pip install -r requirements.txt

if (-not (Test-Path ".env")) {
    Copy-Item ".env.example" ".env"
    Write-Host "Создан backend\.env из .env.example. Для обычной проверки менять в нём ничего не нужно."
}

Write-Host ""
Write-Host "Запускаю API: http://localhost:8001   Документация: http://localhost:8001/docs" -ForegroundColor Green
Write-Host "Код подтверждения при регистрации появится в этом окне. Остановить сервер: Ctrl+C"
Write-Host ""
uvicorn app.main:app --host 0.0.0.0 --port 8001 --reload
