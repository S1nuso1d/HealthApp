# Iteration 25 — compact weekly review QA (22.12.2026)

- Removed the four specific screenshot captions, centered the pinned header, retained Back. Decorative badge omitted on opted-in centered shell only; other feature headers preserve defaults.
- Kept period/record counts, logged-food metric, evidence gating, insufficient-data and non-medical notices. No calculations, API, backend or database changed.
- `testDebugUnitTest`, `assembleDebug`, `lintDebug`: PASS, 2m4s. 177 JVM tests in 61 suites, 0 failures/errors/skips. Lint severity counts: {'Warning': 190, 'Hint': 16}. Graphify 9555 nodes. No new dependencies.
- QA APK SHA256 2EB594A5B505623B6F7CF7E645736E234E1AE1AF37C56EF6F7E1F09EACA5EA74 (113470984 bytes). `adb install -r` Success; remote hash matched. QA healthz dev/database ok.
- Physical screen acceptance NOT_RUN: prior active identity not confirmed as synthetic, so no personal analytics read or account changed. User can inspect installed build. Original checkout and production unchanged.
