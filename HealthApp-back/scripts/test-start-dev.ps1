$ErrorActionPreference = 'Stop'
$script = Join-Path $PSScriptRoot 'start-dev.ps1'
$tokens = $null
$errors = $null
$ast = [System.Management.Automation.Language.Parser]::ParseFile($script, [ref]$tokens, [ref]$errors)
if ($errors.Count -ne 0) { throw "Launcher parse errors: $errors" }
$names = @($ast.ParamBlock.Parameters | ForEach-Object { $_.Name.VariablePath.UserPath })
foreach ($name in @('Port','LanAddress','DiagnosticsOnly')) {
    if ($names -notcontains $name) { throw "Missing launcher option: $name" }
}
$result = & $script -Port 8001 -DiagnosticsOnly 6>&1 | Out-String
if ($result -notmatch 'http://127\.0\.0\.1:8001/healthz') { throw 'Diagnostics must show the USB health endpoint' }
if ($result -notmatch 'Diagnostics only') { throw 'Diagnostics must not start a server' }
try {
    & $script -LanAddress '8.8.8.8' -DiagnosticsOnly 6>&1 | Out-Null
    throw 'Public address accepted'
} catch {
    if ($_.Exception.Message -notmatch 'Private LAN IPv4') { throw }
}
Write-Host 'PASS: syntax, diagnostics, public-address rejection'
