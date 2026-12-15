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
    $dbPassword = New-RandomKey 32
    @"
SECRET_KEY=$secret
DATA_ENCRYPTION_KEY=$dataKey
POSTGRES_PASSWORD=$dbPassword
API_BIND=127.0.0.1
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

if (-not (Select-String -Path ".env.compose" -Pattern '^POSTGRES_PASSWORD=.+' -Quiet)) {
    # Файл создан старой версией скрипта. Если база уже существует, у неё прежний пароль по умолчанию —
    # сохраняем его, иначе API перестанет подключаться. Рекомендуется сменить (см. .env.compose.example).
    $legacyVolume = docker volume ls --format "{{.Name}}" | Select-String 'healthapp_pg$'
    if ($legacyVolume) {
        Add-Content ".env.compose" "POSTGRES_PASSWORD=healthapp"
        Write-Host "ВНИМАНИЕ: найдена база со старым паролем по умолчанию. Смените его: инструкция в .env.compose.example" -ForegroundColor Yellow
    } else {
        Add-Content ".env.compose" ("POSTGRES_PASSWORD=" + (New-RandomKey 32))
        Write-Host "Added POSTGRES_PASSWORD to .env.compose"
    }
}
$env:SECRET_KEY = (Get-Content ".env.compose" | Where-Object { $_ -match '^SECRET_KEY=' }).Substring(11)
$env:DATA_ENCRYPTION_KEY = (Get-Content ".env.compose" | Where-Object { $_ -match '^DATA_ENCRYPTION_KEY=' }).Substring(20)
$env:POSTGRES_PASSWORD = (Get-Content ".env.compose" | Where-Object { $_ -match '^POSTGRES_PASSWORD=' }).Substring(18)
docker compose --env-file .env.compose up -d --build
Write-Host "API: http://localhost:8001/healthz"
Write-Host "Логи: docker compose logs -f api   (там же код подтверждения, если почта не настроена)"
Write-Host "Для публичного HTTPS используйте Cloudflare Tunnel / ngrok и пропишите URL в PROD_API_BASE_URL"
