# Запуск API + Postgres для релиза/локальной проверки.
# Требуется запущенный Docker Desktop.
# Использование: powershell -ExecutionPolicy Bypass -File .\scripts\start-api.ps1

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot\..

function New-RandomKey([int]$length) {
    -join ((48..57 + 65..90 + 97..122) | Get-Random -Count $length | ForEach-Object { [char]$_ })
}

if (-not (Test-Path ".env.compose")) {
    $secret = New-RandomKey 48
    $dataKey = New-RandomKey 48
    @"
SECRET_KEY=$secret
DATA_ENCRYPTION_KEY=$dataKey
ALLOWED_ORIGINS=https://s1nuso1d.github.io,https://healthapp.app
LLM_ENABLED=false
"@ | Set-Content ".env.compose" -Encoding UTF8
    Write-Host "Created .env.compose with new SECRET_KEY and DATA_ENCRYPTION_KEY"
}
elseif (-not (Select-String -Path ".env.compose" -Pattern '^DATA_ENCRYPTION_KEY=.+' -Quiet)) {
    # Файл создан старой версией скрипта: добавляем ключ шифрования токенов интеграций
    Add-Content ".env.compose" ("DATA_ENCRYPTION_KEY=" + (New-RandomKey 48))
    Write-Host "Added DATA_ENCRYPTION_KEY to existing .env.compose (сохраните этот файл!)"
}

$env:SECRET_KEY = (Get-Content ".env.compose" | Where-Object { $_ -match '^SECRET_KEY=' }).Substring(11)
$env:DATA_ENCRYPTION_KEY = (Get-Content ".env.compose" | Where-Object { $_ -match '^DATA_ENCRYPTION_KEY=' }).Substring(20)
docker compose --env-file .env.compose up -d --build
Write-Host "API: http://localhost:8001/healthz"
Write-Host "Логи: docker compose logs -f api   (там же код подтверждения, если почта не настроена)"
Write-Host "Для публичного HTTPS используйте Cloudflare Tunnel / ngrok и пропишите URL в PROD_API_BASE_URL"
