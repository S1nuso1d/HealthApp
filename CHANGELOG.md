# Changelog

## Unreleased — V5.0
- Isolated work from v4.3.14.
- Added safe debug launcher options `-Port`, `-LanAddress`, `-DiagnosticsOnly`, `-InstallDependencies`.
- Dev LAN requires a trusted private network and non-default signing key. Health-check diagnostics do not start a server or touch the working DB.
- Added PowerShell launcher regression test.
- Android: only debug allows local cleartext, server health probe runs off UI thread, endpoint changes blocked with active tokens or unsynced data, origin guards for authorization/refresh and separate external catalog client. 52/52 tests, debug assemble/install, release resource processing passed.

- Restored original Alembic revision chain and added a merge revision; tested fresh and both heads, plus disposable backup copy. Working DB untouched.

- Health Connect: daily measurements are no longer fabricated workout rows; partial permissions, pagination, manual versioned steps upload, idempotency, ownership, stale/deletion handling and measured calendar/analytics totals added.

- Product catalog: cache and rate limits for existing OFF, normalized explicit nutrients, RU local casefold search, bounded pagination, explicit search/selection, truthful unavailable state; obsolete test request fixtures corrected.

- Wearable setup: Health Connect-first guidance, explicit contributor-app diagnostics and clear experimental BLE label; no claims of paired hardware.

- Data integrity and security: hold unknown/mismatched/rejected offline operations, scope new ones to authenticated server+owner; retain original timestamp for new hydration; redact query/exception diagnostics; WebSocket bearer header preferred. Full regression 208 passed, 2 skipped; Android 65/65 and APK installed.

## Unreleased - V5.1
- Real Health Connect SDK identity upserts, explicit source provenance, 30-day user-triggered import, normalized UTC and collision protection; no automatic deletion based on missing data.
- Correct historical analytics on meal updates/deletes and actual timestamp validation; per-owner write serialization for sleep across manual/legacy/HC paths.
- Russian product ranking, Android load-more/retry/dedup in catalog and dish search, portion mass/source snapshots and safe volume handling.
- Verified wearable contributor labels and model-specific setup research, no false paired-hardware indicators.
- Strict migration guard, documented unresolved existing foreign-key violations, isolated QA build and complete source screen inventory, accessibility labels.
