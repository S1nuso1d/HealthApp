# Local development launcher. Default: USB / emulator loopback.
# LAN is opt-in and binds only the selected private IPv4 address.
[CmdletBinding()]
param(
    [ValidateRange(1,65535)][int]$Port = 8001,
    [string]$LanAddress,
    [switch]$DiagnosticsOnly,
    [switch]$InstallDependencies
)

$ErrorActionPreference = 'Stop'
$backend = Join-Path $PSScriptRoot '..\backend'
$bindAddress = '127.0.0.1'

function Test-PrivateIPv4([string]$Address) {
    $ip = $null
    if (-not [Net.IPAddress]::TryParse($Address, [ref]$ip) -or
        $ip.AddressFamily -ne [Net.Sockets.AddressFamily]::InterNetwork -or
        $ip.ToString() -ne $Address) { return $false }
    $bytes = $ip.GetAddressBytes()
    return ($bytes[0] -eq 10 -or
        ($bytes[0] -eq 172 -and $bytes[1] -ge 16 -and $bytes[1] -le 31) -or
        ($bytes[0] -eq 192 -and $bytes[1] -eq 168))
}

if ($LanAddress -and -not (Test-PrivateIPv4 $LanAddress)) {
    throw 'Private LAN IPv4 required (10/8, 172.16/12, 192.168/16).'
}

try {
    $addresses = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction Stop |
        Where-Object { $_.AddressState -eq 'Preferred' -and (Test-PrivateIPv4 $_.IPAddress) })
} catch {
    $addresses = @()
    Write-Warning 'Windows network interface information is unavailable.'
}
foreach ($address in $addresses) {
    Write-Host "Candidate LAN URL: http://$($address.IPAddress):$Port/"
}
if ($LanAddress) {
    $selected = $addresses | Where-Object { $_.IPAddress -eq $LanAddress } | Select-Object -First 1
    if (-not $selected) { throw 'LAN address is not assigned to an available local interface.' }
    $profile = Get-NetConnectionProfile -InterfaceIndex $selected.InterfaceIndex -ErrorAction Stop
    if (-not ($profile | Where-Object { $_.NetworkCategory -eq 'Private' })) {
        throw 'HTTP LAN development requires a trusted Private Windows network profile.'
    }
    $bindAddress = $LanAddress
}

$base = "http://${bindAddress}:$Port"
Write-Host "HealthApp health endpoint: $base/healthz"
Write-Host "USB health endpoint: http://127.0.0.1:$Port/healthz"

if ($DiagnosticsOnly) {
    try {
        $health = Invoke-RestMethod -Uri "$base/healthz" -TimeoutSec 3 -ErrorAction Stop
        if ($health.status -eq 'ok' -and $health.database -eq 'ok' -and $health.version) {
            Write-Host "Backend ready (version $($health.version))."
        } else {
            Write-Warning 'Unexpected or degraded backend health response.'
        }
    } catch { Write-Warning 'Backend health endpoint is not ready.' }
    Write-Host 'Diagnostics only; server was not started.'
    return
}

if ([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() |
    Where-Object { $_.Port -eq $Port }) {
    throw "TCP port $Port is already listening. Run -DiagnosticsOnly or select another port."
}
Push-Location -LiteralPath $backend
try {
    $environment = $env:APP_ENV
    if (-not $environment -and (Test-Path -LiteralPath '.env')) {
        $setting = Select-String -LiteralPath '.env' -Pattern '^\s*APP_ENV\s*=\s*(.*)$' | Select-Object -First 1
        if ($setting) { $environment = $setting.Matches[0].Groups[1].Value.Trim().Trim('"', "'") }
    }
    if ($environment -and $environment -notin @('dev','development')) {
        throw 'This HTTP launcher is for dev environments only.'
    }
    if (-not (Test-Path -LiteralPath '.venv\Scripts\python.exe')) {
        if (-not (Get-Command python -ErrorAction SilentlyContinue)) { throw 'Python is not available.' }
        & python -m venv .venv
        if ($LASTEXITCODE -ne 0) { throw 'Virtual environment creation failed.' }
        $InstallDependencies = $true
    }
    $python = (Resolve-Path -LiteralPath '.venv\Scripts\python.exe').Path
    if ($InstallDependencies) {
        & $python -m pip install -r requirements.txt
        if ($LASTEXITCODE -ne 0) { throw 'Dependency installation failed.' }
    }
    if (-not (Test-Path -LiteralPath '.env')) { Copy-Item -LiteralPath '.env.example' -Destination '.env' }
    # Check the effective settings rather than trusting one .env file.
    & $python -c 'from app.core.config import settings; import sys; sys.exit(0 if settings.APP_ENV in ("dev","development") else 1)'
    if ($LASTEXITCODE -ne 0) { throw 'Effective backend configuration is not development.' }
    if ($LanAddress) {
        & $python -c 'from app.core.config import settings, DEV_SECRET_KEY; import sys; k=settings.SECRET_KEY; sys.exit(0 if len(k)>=32 and k not in (DEV_SECRET_KEY,"change-me-to-a-long-random-string") else 1)'
        if ($LASTEXITCODE -ne 0) { throw 'LAN mode requires a non-default development SECRET_KEY of at least 32 characters. Do not copy production secrets.' }
        Write-Host 'If Windows Firewall blocks access, allow only this TCP port on the Private profile for LocalSubnet. Do not disable the firewall.'
        Write-Host "Phone server address: $base/"
    } else {
        Write-Host "USB: adb reverse tcp:$Port tcp:$Port ; emulator: http://10.0.2.2:$Port/"
    }
    Write-Host 'In a second shell run this launcher with the same options and -DiagnosticsOnly to verify readiness.'
    & $python -m uvicorn app.main:app --host $bindAddress --port $Port --reload
    if ($LASTEXITCODE -ne 0) { throw "Uvicorn exited with code $LASTEXITCODE." }
} finally { Pop-Location }
