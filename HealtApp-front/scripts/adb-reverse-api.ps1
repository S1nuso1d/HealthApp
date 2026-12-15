# Проброс USB: телефон 127.0.0.1:8001 → ПК :8001
# Запускай после каждого переподключения кабеля / перезапуска adb.
$ErrorActionPreference = "Stop"

# Ищем adb: сначала в переменных Android Studio, затем в стандартной папке SDK
$candidates = @()
if ($env:ANDROID_HOME) { $candidates += Join-Path $env:ANDROID_HOME "platform-tools\adb.exe" }
if ($env:ANDROID_SDK_ROOT) { $candidates += Join-Path $env:ANDROID_SDK_ROOT "platform-tools\adb.exe" }
$candidates += Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$adb = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $adb) {
    throw "adb не найден. Установите Android SDK Platform-Tools (Android Studio -> SDK Manager) или задайте переменную ANDROID_HOME."
}

& $adb start-server | Out-Null
& $adb wait-for-device
& $adb reverse tcp:8001 tcp:8001
Write-Host "OK. Текущий reverse:"
& $adb reverse --list
Write-Host ""
Write-Host "В приложении URL должен быть: http://127.0.0.1:8001/"
Write-Host "Backend на ПК: uvicorn ... --host 0.0.0.0 --port 8001"
