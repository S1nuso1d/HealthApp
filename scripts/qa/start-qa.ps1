# Start the existing isolated HealthApp QA profile, never production.
[CmdletBinding()]
param(
    [string]$LanAddress = '127.0.0.1',
    [string]$ControlDir = $env:HEALTHAPP_QA_CONTROL,
    [string]$PythonPath = $env:HEALTHAPP_QA_PYTHON,
    [switch]$CheckOnly
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$backend = Join-Path $root 'HealthApp-back\backend'
if (-not $ControlDir) {
    $candidates = @(Get-ChildItem -LiteralPath (Join-Path $env:LOCALAPPDATA 'Temp') -Directory -Filter 'healthapp-v51-manual-*' -ErrorAction SilentlyContinue | Where-Object {
        (Test-Path -LiteralPath (Join-Path $_.FullName 'database-url.txt')) -and
        (Test-Path -LiteralPath (Join-Path $_.FullName 'ui-b-test-secret.txt'))
    })
    if ($candidates.Count -ne 1) { throw 'Set -ControlDir to the existing private QA configuration directory.' }
    $ControlDir = $candidates[0].FullName
}
$ControlDir = (Resolve-Path -LiteralPath $ControlDir).Path
if (-not $PythonPath) {
    $PythonPath = Join-Path $backend '.venv\Scripts\python.exe'
    if (-not (Test-Path -LiteralPath $PythonPath)) {
        $PythonPath = Join-Path (Split-Path $root -Parent) 'HealthApp\HealthApp-back\backend\.venv\Scripts\python.exe'
    }
}
if (-not (Test-Path -LiteralPath $PythonPath -PathType Leaf)) { throw 'Pass -PythonPath for an existing QA Python virtual environment.' }
$PythonPath = (Resolve-Path -LiteralPath $PythonPath).Path
$ip = $null
if (-not [Net.IPAddress]::TryParse($LanAddress, [ref]$ip) -or $ip.AddressFamily -ne [Net.Sockets.AddressFamily]::InterNetwork -or $ip.ToString() -ne $LanAddress) { throw 'Use an IPv4 address.' }
if ($LanAddress -ne '127.0.0.1') {
    $b = $ip.GetAddressBytes()
    if (-not ($b[0] -eq 10 -or ($b[0] -eq 172 -and $b[1] -ge 16 -and $b[1] -le 31) -or ($b[0] -eq 192 -and $b[1] -eq 168))) { throw 'Only private LAN addresses are allowed.' }
    $iface = Get-NetIPAddress -IPAddress $LanAddress -AddressFamily IPv4 -ErrorAction Stop | Select-Object -First 1
    if (-not (Get-NetConnectionProfile -InterfaceIndex $iface.InterfaceIndex | Where-Object NetworkCategory -eq Private)) { throw 'LAN requires a trusted Private Windows network profile.' }
}
$dbUrl = [IO.File]::ReadAllText((Join-Path $ControlDir 'database-url.txt')).Trim()
if ($dbUrl -notmatch '^sqlite:///(?<file>[A-Za-z]:/[^?]+/qa\.db)$' -or -not (Test-Path -LiteralPath $Matches.file -PathType Leaf)) { throw 'Existing isolated qa.db is missing; refusing to create or open another database.' }
$mailPath = Join-Path $ControlDir 'qa-mail-enabled.json'
$mailEnabled = (Test-Path -LiteralPath $mailPath) -and ((Get-Content -LiteralPath $mailPath -Raw | ConvertFrom-Json).enabled -eq $true)
if ($mailEnabled -and (-not (Test-Path -LiteralPath (Join-Path $ControlDir 'qa-mail-settings.ps1')) -or -not (Test-Path -LiteralPath (Join-Path $ControlDir 'qa-smtp-app-password.dpapi')))) { throw 'Mail is enabled but its local credential setup is missing.' }
$base = "http://${LanAddress}:18005"
Write-Host "QA API: $base/healthz"
$listener = @(Get-NetTCPConnection -LocalPort 18005 -State Listen -ErrorAction SilentlyContinue)
if ($listener.Count -gt 0) {
    if ($listener.LocalAddress -notcontains $LanAddress) { throw 'Port 18005 is already in use at another address. Do not stop an unrelated process.' }
    $health = Invoke-RestMethod -Uri "$base/healthz" -TimeoutSec 5
    if ($health.status -ne 'ok' -or $health.database -ne 'ok') { throw 'Existing listener did not report healthy QA.' }
    Write-Host 'QA already running and healthy; nothing restarted.'
    return
}
if ($CheckOnly) { Write-Host 'QA configuration located, port available; no server started.'; return }
$env:PYTHON_DOTENV_DISABLED = '1'
$env:PYTHONDONTWRITEBYTECODE = '1'
$env:APP_ENV = 'dev'
$env:DATABASE_URL = $dbUrl
$env:SECRET_KEY = [IO.File]::ReadAllText((Join-Path $ControlDir 'ui-b-test-secret.txt')).Trim()
if ($env:SECRET_KEY.Length -lt 32) { throw 'Missing or invalid QA signing key.' }
$env:DATA_ENCRYPTION_KEY = $env:SECRET_KEY
$env:AVATAR_DIR = Join-Path $backend 'uploads\avatars'
$env:FOOD_IMAGES_DIR = Join-Path $backend 'uploads\food_images'
# Do not inherit credentials for other environments or external providers.
foreach ($name in @('SMTP_HOST','SMTP_USER','SMTP_PASSWORD','SMTP_FROM','BREVO_API_KEY','BREVO_SENDER_EMAIL','LLM_API_KEY','RECEPTORIA_BASE_URL','RECEPTORIA_SERVICE_TOKEN','RECEPTORIA_BOT_USERNAME','FATSECRET_CONSUMER_KEY','FATSECRET_CONSUMER_SECRET','HTTP_PROXY','HTTPS_PROXY','ALL_PROXY')) {
    [Environment]::SetEnvironmentVariable($name, '', 'Process')
}
$env:RECEPTORIA_ENABLED = 'false'; $env:RECEPTORIA_IMPORT_ENABLED = 'false'
$env:LLM_ENABLED = 'false'; $env:AI_FALLBACK_ENABLED = 'false'; $env:RATE_LIMIT_ENABLED = 'true'
$env:NO_PROXY = '127.0.0.1,localhost,::1'
$aiPath = Join-Path $ControlDir 'qa-local-ai-settings.json'
if (Test-Path -LiteralPath $aiPath) {
    $ai = Get-Content -LiteralPath $aiPath -Raw | ConvertFrom-Json
    if ($ai.LLM_PROVIDER -ne 'ollama' -or $ai.LLM_BASE_URL -ne 'http://127.0.0.1:11434') { throw 'Only the existing loopback Ollama configuration is supported.' }
    foreach ($name in @('LLM_ENABLED','LLM_PROVIDER','LLM_BASE_URL','LLM_MODEL_NAME','LLM_MEAL_PLAN_MODEL','LLM_VISION_MODEL_NAME','LLM_TIMEOUT_SECONDS','AI_FALLBACK_ENABLED')) {
        if ($null -ne $ai.$name) { [Environment]::SetEnvironmentVariable($name, [string]$ai.$name, 'Process') }
    }
    if ($env:LLM_ENABLED -ieq 'true') {
        try { $null = Invoke-RestMethod -Uri 'http://127.0.0.1:11434/api/tags' -TimeoutSec 3 } catch { Write-Warning 'Local Ollama is not running. Start it separately; QA diaries still work.' }
    }
}
Push-Location -LiteralPath $backend
try {
    if ($mailEnabled) { . (Join-Path $ControlDir 'qa-mail-settings.ps1') }
    & $PythonPath -m uvicorn app.main:app --host $LanAddress --port 18005
    if ($LASTEXITCODE -ne 0) { throw "QA backend exited with code $LASTEXITCODE." }
} finally {
    Pop-Location
    foreach ($name in @('SMTP_PASSWORD','SECRET_KEY','DATA_ENCRYPTION_KEY')) { [Environment]::SetEnvironmentVariable($name, '', 'Process') }
}
