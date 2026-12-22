# Monochrome QA

## Iteration 11 — strict monochrome (22.12.2026)
- New independent third color mode (Classic / Single accent / Monochrome) in Profile → Personalization → Color mode. Retains custom seed and legacy setting; atomically persists mode. Grayscale neutral surfaces and four distinct grayscale diary role tones, separate ring order text on dashboard/activity. Other modes unchanged; clinical/status categories and festive settings remain independent. Nutrition/water already labels single-metric charts and macros.
- Source commit 8e9a86e; Android QA JDK21 testDebugUnitTest / assembleDebug / lintDebug PASS, 133 tests in 47 suites (0 failures/errors/skips), lint 0 errors, 184 warnings, 14 hints. Graphify 9113 nodes. APK SHA256 86CCB99A500044D90C23621D74B5A2096748E337A5359B71D27A359935673069, 61720642 bytes.
- ADB install -r Success; exact remote SHA verified, cold start 2343 ms, focus QA, server healthz OK, existing QA server not restarted; no original checkout, user diary, production, push or real sync changes.
- Physical QA: Profile and Color mode row exposed after scroll, QA foreground and unlocked confirmed. Automation could not confirm the sheet/radio selection; no setting changed, no logout/data reads or writes. Mode selection, visual comparison and persistence require user verification; app left open for manual test.
