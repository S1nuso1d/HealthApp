# Local Wi-Fi development (HealthApp V5)

Use a test account and a trusted private Wi-Fi network. Debug HTTP is not encrypted; never send real health data or production credentials over an untrusted network. No production config is changed.

From the checkout's HealthApp-back directory in PowerShell:

    .\scripts\start-dev.ps1 -DiagnosticsOnly

Pick the IPv4 address for the same Wi-Fi network as the phone (the script lists candidates including VPN/virtual adapters; ignore ones that don't connect to the phone). Ensure Windows marks that network Private. Create the local `.env` from `.env.example` if needed, set APP_ENV=dev and a unique development SECRET_KEY (at least 32 characters). Changing an existing key invalidates its tokens; do not change production/working secrets. Use a disposable development DB.

    .\scripts\start-dev.ps1 -LanAddress <computer-wifi-ip> -Port 8001

In a second terminal:

    .\scripts\start-dev.ps1 -LanAddress <computer-wifi-ip> -Port 8001 -DiagnosticsOnly

If the phone cannot reach /healthz, check router client isolation and Windows Firewall. Allow TCP 8001 only for Private profile and LocalSubnet if needed, then remove rule when no longer needed. Do not disable firewall. In Android debug settings select http://<computer-wifi-ip>:8001/ and sign in to that server; check real reads/writes on a test account.

USB: stop the LAN server, start .\scripts\start-dev.ps1 without LanAddress, then adb reverse tcp:8001 tcp:8001 and set Android endpoint to http://127.0.0.1:8001/. Emulator default endpoint is http://10.0.2.2:8001/. HTTPS production remains independent.

Verified: PowerShell regression test and real isolated loopback /healthz with disposable DB. Real phone Wi-Fi request, login, and synthetic 250 ml save/read via Android shell succeeded against separate temporary SQLite. App UI and USB acceptance remain pending.

USB transport subsequently verified with the actual phone on temporary adb reverse port 18003; mapping removed afterward and existing tcp:8001 preserved. Full app UI sign-in and production remain separate.

## Manual QA app over Wi-Fi (V5.1)

The isolated QA APK can target a private IPv4 address without changing the normal debug/release configuration. Seed a new disposable QA SQLite with `HealthApp-back/backend/scripts/seed_v51_ui_audit.py`, start the QA backend on the specific trusted LAN address and port 18005, and use only synthetic data (HTTP is not encrypted). Build from `HealtApp-front`:

    .\gradlew.bat --offline '-PhealthappUiAudit=true' '-PhealthappQaLanAddress=192.168.X.Y' :app:assembleDebug

Replace the example address with the actual private IPv4. Verify the QA APK metadata before installing: `com.healthapp.android.debug.qa`. This opt-in property is rejected outside QA builds and accepts only RFC 1918 IPv4. Without it, QA still defaults to isolated loopback port 18005. ADB/USB is needed only for convenient install unless Android wireless debugging is paired; runtime requests travel over LAN. Do not send real health measurements or production credentials over this test HTTP server. Stop the separate QA server when manual testing is complete; preserve the working DB unchanged.
