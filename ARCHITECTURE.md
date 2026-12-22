# Architecture V5

Android → HealthApp FastAPI → storage; preserve existing Compose architecture and user-defined design. Backend owns normalized catalog and health record contracts; third-party APIs should be server-side unless existing verified adapter requires otherwise.

- Network: local debug USB/emulator uses loopback; opt-in LAN selects a trusted local private IPv4 address. Production remains HTTPS. A selected server is a security boundary: tokens, requests, caches and queued writes must not silently cross it.
- Health Connect: aggregate genuine per-day measurements, distinguish denied/missing/zero and source/device, no synthetic workouts. Keep existing API compatibility until a verified migration permits stable external IDs and change/delete sync.
- Catalog: use existing service and provider clients; preserve attribution, original basis and nullable nutrients, do not persist a provider's records unless its license allows it.
- Wearables: source-provided Health Connect records first; do not infer a hardware model from writer-app package. Gadgetbridge can serve as separate optional writer; direct BLE experimental until tested.
- Receptoria: the previously agreed M04 read-only integration remains separate from V5, no medical-data exchange with Telegram by default.
