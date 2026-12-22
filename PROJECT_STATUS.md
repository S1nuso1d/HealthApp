# HealthApp V5.0 — Project status

Baseline: `v4.3.14` / `0dc1306561d2b2139295597fe84e4b2957f5c055`.
Working branch: `feature/backend-data-integrations-v5` (isolated checkout created from exact tag).
Original checkout and working database are unchanged.

## Stage 0 — targeted audit (2026-12-22)

- Git and tag verified locally. Original tracked tree clean; local .codex/ and .serena/ preserved.
- RTK 1.4.0, Git 2.45.1, Graphify 0.9.131, ADB, Docker, Gradle wrapper, Playwright CLI, Python 3.12.10 / pytest 8.4.1 / Alembic 1.18.4 available. GitHub and Context7 available. Chrome DevTools configured in desktop MCP; Serena not exposed as callable MCP in this session. Graphify query did not return under sandbox; read existing graph report instead. No extra installations.
- ADB read-only sandbox failed; escalated read succeeded on connected Xiaomi device.
- LAN security: server-origin isolation is necessary for JWT refresh, WebSocket, and offline writes. Release HTTP must remain disabled.
- Health Connect: partial grants blocked by combined sleep+steps gate; raw read pagination missing; the fixed lookback and synthetic walking records distort history; overlapping sleep can roll back imports; existing import cannot update source totals downward.
- Catalog: existing OFF/FatSecret integrations, no need to recreate. Search lacks pagination and robust throttle; name deduplication can merge distinct products; uncertain nutrient basis and missing data need normalization.
- Wearables: direct Mi Band path requires an auth key; Wear OS listener is not sensor ingestion. Health Connect and optional Gadgetbridge export are preferred; no physical model support claimed.
- Alembic baseline has `0006_sleep_overlap`; read-only check of the original SQLite confirmed `0010_meal_preferences` in alembic_version. Do not stamp/reset; verify on copies before new schema changes. [Historical files](https://github.com/S1nuso1d/HealthApp/tree/94508fc142ddebfd197f051dc0d595148f52f20b/HealthApp-back/backend/alembic/versions).

## HA-V5-04 — LAN
- PowerShell launcher and tests implemented. Red: original launcher missing Port parameter. Green: syntax, diagnostics, public IP rejection.
- HTTP smoke test on temporary SQLite at loopback port 18001: /healthz returned status=ok, database=ok, environment=dev, version=1.1.0; diagnostic command verified readiness. Test service stopped.
- Targeted backend auth, resource isolation and security-hardening pytest run: exit 0 (25 passing tests, no failures).
- No working database, firewall, or production configuration changes.
- Actual phone route to private PC IP used wlan0; fresh temporary backend returned /healthz, login succeeded, and a synthetic 250 ml hydration write/read succeeded over Wi-Fi using curl from Android shell. No adb reverse used for this route. App UI login/acceptance remains separate; no claim of production release.

## Remaining
- HA-V5-04 technical implementation verified: 52/52 Android tests; assembleDebug PASS; release resource processing PASS; debug APK installed (adb install -r Success). Android UI with real test account and USB recheck pending. Persistent origin binding across future default changes belongs to V5-05.
- HA-V5-02 per-type Health Connect permissions and honest history, then coherent server sync after migration review.
- HA-V5-01 provider/cache/nutrient quality, HA-V5-03 verified wearable setup, HA-V5-05 security/data reliability.

## Migration preflight (HA-V5-02/05)
- Restored the five original scripts byte-for-byte from 94508fc. Added merge revision 7217297a4e06 without modifying historical IDs or performing DDL in the merge itself.
- PASS: synthetic fresh, 0006_sleep_overlap and 0010_meal_preferences databases upgraded to one head; read-only backup copy of actual SQLite upgraded too, all existing table row counts unchanged. Backup copy removed; original DB remains 0010_meal_preferences. No stamp, reset or working migration. Actual database upgrade requires a separate maintenance step with backup.

## HA-V5-02 first slice
- Removed all three paths creating fictitious activities from aggregate steps. Corrected local date aggregation, partial permissions, raw read pagination and missing/zero handling.
- Versioned server import with source IDs, owner checks, stale/replay guards, tombstones and per-record isolation; manual Android step sync and backend calendar/summary integration implemented. No additional migration beyond restored graph.
- Health Connect is present on connected Xiaomi Android 14, but all requested read permissions were denied; manual granting and real data comparison still required. Other types remain legacy, no automatic or offline v1 sync, no history/background permission claims.
- Targeted integrated backend tests 16/16 pass; original broader suite contains four reproduced baseline failures in catalog/meal fixtures (see next report).

- Final Android: 56/56 unit tests, assembleDebug and adb install -r PASS. Broad backend suite: 189 pass, 2 skip, 4 fail; all four independently reproduced on 59ac105 (catalog owner/photo, catalog author deletion, missing meal_time fixture). Integrated follow-up 16/16 pass including tombstone fallback. No real Health Connect data claimed.

## HA-V5-01 first slice
- 33/33 targeted backend, Android 60/60 and assembleDebug PASS. Whole backend before final two targeted refinements: 200 passed, 2 skipped; fixed four invalid baseline test fixtures (form vs JSON and missing required meal_time), not API validation. Final frozen backend suite: 202 passed, 2 skipped (Tesseract missing), 3 existing deprecation warnings.
- OFF actual Russian search and known barcode succeeded once, provider later returned unavailable through authenticated app API. Explicit external-only search, local suggestions, stable bounded pagination and selected-product resolve. No new paid license or credentials.

## HA-V5-03 first slice
- Key-free Health Connect-first onboarding guidance and contributor metadata diagnostics are working at code/test level. No automatic Mi Band pairing, no unsupported hardware claims. Android unit/build: 62 passed, 0 failures; manual device writer verification pending.

## HA-V5-05 first slice and final integration baseline
- New session origin pinned and scoped queued replay; old unknown or rejected entries held without deletion; privacy redaction of URL queries/exceptions; WebSocket bearer header, active-account check, legacy query support.
- Final backend full regression 208 passed, 2 skipped (Tesseract), 3 pre-existing deprecation warnings. Android 65 unit tests / 0 failures; assembleDebug and install -r latest APK successful. Real phone Wi-Fi and USB /healthz verified; synthetic LAN login and write/read; originals untouched.
- Limitations: re-login for verified new scope; legacy unknown queues held pending manual recovery; queue replay key does not dedupe an initial successful-but-timed-out request with a different key; no complete legacy corruption recovery, live health permission, full physical device or PostgreSQL production acceptance. Original SQLite read-only revision recheck remains 0010_meal_preferences.
- Detailed handoff: docs/integrations/V5_REPORT_RU.md. Graphify code update used AST-only; no external API keys or services installed.

## HealthApp V5.1 - 2026-12-22

- Continued from `c0ab136` in the same isolated V5 worktree. Original checkout and working database unchanged; no push or production changes.
- Health Connect: authenticated manual upserts for real SDK records using package, stable ID and lastModifiedTime; no synthetic workouts or guessed measurements. Up to 30 days within granted history. UTC normalization, date validation, exact legacy reconciliation, collision preservation, historical analytics rebuild and source-version skew guard. Automatic/background sync is deliberately disabled until per-account checkpoints and deletion reconciliation exist; server supports explicit tombstones.
- Catalogue: Russian casefold and ё/е, exact/prefix/substring + bounded typo fallback, deterministic pagination, explicit remote retry, dedup and source/portion snapshots. No new paid service. See `docs/integrations/FOOD_SOURCES_V51.md`.
- Wearable contributor matrix: exact known writer apps, raw unknown package ID; hardware pairing not inferred. See `docs/integrations/WEARABLES_V5.md`.
- Migration guard: fresh head `7217297a4e06` verified; original SQLite revision `0010_meal_preferences` has two pre-existing social foreign-key violations. Strict rehearsal refuses; diagnostic-only disposable clone upgraded with all old rows retained, both sleep triggers retained, no new FK violations. Real migration blocked; restoration/retention policy required. See `docs/integrations/MIGRATION_V51.md`.
- Sleep: all manual/import write paths serialize on owner; disposable PostgreSQL 18.3 two-session race verified, overlapping import rejected after manual commit. Final backend regression 232 passed / 2 skipped (optional OCR/Tesseract), three deprecation warnings. Test DBs only.
- Source inventory: 35 registered routes, nested dialogs and navigation map; two accessibility labels clarified without redesign. See `docs/design/SCREEN_INVENTORY.md` and `docs/audit/ANDROID_AUDIT.md`. QA-only separate app ID and synthetic test backend; real-device results are recorded in the V5.1 report.

- Final Android: 78/78 tests, normal assembleDebug and lintDebug PASS (0 errors, 180 warnings, 14 hints), separate QA install PASS. Physical real HC: 8,423 stable raw records in three types, 20 canonical step days, live today vs stored and 20/20 calendar matching; retries without duplicated records. Vitals 30-day distance rendered. 34 stable routes visual smoke test, one transient splash. Final report: docs/integrations/V51_REPORT_RU.md. Temporary QA health-data copy removed; original app/stored data unchanged.

## HealthApp V5.1 — approved product UI B (22.12.2026)

- User explicitly retained Dashboard as-is; source diff under features/dashboard is empty. Implemented approved Profile, Community, Achievements, Device Center, meal editor/search, Settings. Full scope and exclusions: docs/audit/product-quality/IMPLEMENTATION_B_RU.md and APPROVAL_REGISTER.md.
- Profile compact default hybrid, grouped actions and direct devices/achievements; import and existing export functionality under Privacy. Community compact header, real friends/clubs routes, appropriate create action in loading/error/content or empty CTA, stories/challenges remain. Achievements two tabs with server-provided rank list above tabs; seven ranks up to Diamond, no change to accumulated points or schema.
- Health Connect first; actual permissions, observed contributor sources and last import in current screen session; direct BLE secondary and experimental, no acquisition instructions or unsupported hardware claims. Device pairing not verified.
- Meal editor uses scroll/IME-aware full-screen dialog, retains form until successful save, supports decimal comma/point and preserves small prefilled values; no Additional block. Search library segmented row directly above bottom methods card; recent list scrolls above and no global nav. Existing manual/portion/library and camera routes remain.
- Backend 241 passed, 2 skipped (optional OCR), 3 existing warnings. Standard Android 85 unit tests passed, zero failures, assembleDebug and lintDebug PASS (0 errors, 180 warnings, 14 hints). Separate QA Wi-Fi APK assembled, verified com.healthapp.android.debug.qa with private 192.168.31.198:18005 and UI_AUDIT enabled; installed with adb install -r after user consent. QA server restarted using same disposable SQLite after verified backup; original listener 8001 unmodified. Authenticated /achievements/me confirms all seven ranks. New QA signing key may require re-login; old credentials/genuine data not accessed. Physical acceptance to be documented separately.
- No production deploy, main merge, push, working SQLite migration, reset or source changes to original checkout. Remaining: actual device acceptance on changed UI, physical wearable model/firmware, migration/retention decision and unapproved audit items.

- Physical QA completed targeted checks: synthetic real login, Profile → Devices, Community states, rank list (seven) and Tournament, privacy transfer buttons, nutrition entry/search. First IME capture showed offscreen title, fixed query+CTA directly below title; second QA reinstall preserved test session and device UI verified title/field/button above keyboard and Back to browse/dashboard. Final user session restored. Verified QA backup and identical test account profile/diary row counts before/after restart; new secret did not affect any stored integration credential (none existed). See docs/audit/product-quality/IMPLEMENTATION_B_QA_RU.md. Physical editor save, actual wearable connection, import/export actions and broad accessibility/release remain unverified.

## HealthApp V5.1 — second manual QA iteration
- Based on 38cc08f, mapped 20 user reference crops and implemented directly requested changes; product analytics proposal kept separate. See docs/audit/product-quality/ITERATION_2_RU.md and NEXT_PRODUCT_DIRECTION_RU.md.
- Backend workout API isolated reproduction corrected reversed/mixed timezone 200→422, manual/GPS CRUD+ownership, observed zero, partial profile update preserve manual КБЖУ; full final 248 passed, 2 skipped, 3 existing warnings. Current QA live authenticated history/today/detail before update returned 200; after QA restart invalid reversed interval returns 422 and history 200. No migration or actual user diary writes.
- Android scoped note avg_power_w, same initial+offline retry key, authoritative zero/missing overlay, compact step sync. Existing transaction gap and 7-day projection vs 30-day import not solved.
- QA restart explicitly approved; backup quick_check passed, same disposable DB and session key, healthz healthy, original server 8001 same PID. Verified test account profile and four diary row counts unchanged. Latest QA install and physical continuation documented separately. Production, working DB and original checkout unchanged. No push.

- Final normal Android 88 tests PASS; assembleDebug and lintDebug PASS (0 errors, 182 warnings, 14 hints). Separate QA Wi-Fi apk final installed, session preserved. Auth logo/week rings/activity controls/profile/social navigation physically smoke-tested; workout details/sync and full weight UI not run. No new HC permissions/import, cross-account live source concern recorded separately. Exact user device Xiaomi Smart Band 8/Mi Fitness, official native export not shown in user's menu, model-specific support remains pending. QA report docs/audit/product-quality/ITERATION_2_QA_RU.md.
## Third manual QA iteration
- Updated five legacy screens; profile theme-aligned bounded forms, visual appearance previews, duplicate health actions removed only from that page.
- Weekly UI preserves deterministic results if AI is unavailable; historical nutrition records remain editable in calendar without duplicate Earlier section.
- Local search scope and completed-query chips; explicit RU/world fallback with shared bounded request budget. Actual external gateway intermittent (200 with 20 raw entries once, 503 later); full client did not confirm live multiple items.
- Bounded passive Band 8 discovery (no pairing or sync), not a physical compatibility claim.
- Full backend 249 passed/2 skipped; catalog after timeout adjustment 12 passed; Android 92 passed, assembleDebug and lintDebug 0 errors. Device QA awaiting user approval.

## Fourth expanded QA iteration (22.12.2026)
- Reproduced sleep chart swipe failure on phone; minimum 30-day navigable history, fixed on both interim and final device QA. Compact friend/channel/recommendations/cycle/pills/empty workout summary; confirmed and fixed pill time control wrapping on device.
- Corrected validation, error redaction, numeric form handling, nutrition atomic receipt/owner-scope replay and exact offline payload; weekly trends, stable ordering, feed deletion cascade, polls, cycle and reminder bounds, disabled AI/FatSecret statuses.
- Final tests: backend 350 passed/2 skipped; HTTP 172/172 methods/routes observed 2xx, 169 also 4xx; 1306 ASGI responses. Android 99 passed/0 errors, normal and QA builds, lint 0 errors. Final Wi-Fi QA APK installed; QA server healthz OK; test@test.com restored. Original 8001 and baseline diary row counts preserved.
- Real synthetic QA: same meal key 200/200 and one row; manual comma-input meal, sleep and hydration saved; sleep swipe and pill layout verified. Remaining Android per-field/device flows not all verified, no external/provider/production acceptance. Passive BLE discovered no device; no pairing/actual health import.
- Detailed report docs/audit/product-quality/ITERATION_4_FULL_QA_RU.md, complete HTTP matrix, device/source/form matrices and 30 proposals. Keep open blockers below.

## Iteration 5 — eleven approved UX/PROD items (22.12.2026)
- UX-04/05/07: preserve local results and scroll/query/page across portion selection, bounded retry, field-specific input errors. UX-09: actual wake date and duration. UX-12/13/14: separate Android permission status, preserve profile draft/recovery and truthful weight chronology/source.
- PROD-05: typed diary evidence, owner-only dismissal, deterministic default; optional AI wording only after exact aggregate disclosure and active owner consent. Model can choose only predefined A/B variants, not provide new health facts; no provider contacted in QA.
- PROD-14: shared accessible loading/error/empty states, safe insets/IME, respect reduced motion; approved Home layout unchanged.
- PROD-11/12: separate M04 integrations (default disabled), single Receptoria link truth, explicit owner consent, read-only recipe, versioned portion preview/confirmed atomic import with complete sourced nutrition only. Random encrypted per-account ref survives ordinary retries but is removed on erasure, never derived from reused numeric IDs. Receptoria independent unlink, local isolated clone feature/receptoria-m04-local eb83e61; original dirty checkout unchanged. Actual ASGI cross-peer test passed with synthetic data; unknown macros block diary import. Real Telegram/verified AppLink/R16/staging absent, no real integration enabled.
- HealthApp 360 backend PASS/2 skipped and 111 Android PASS. Receptoria 128 PASS. Both final normal/QA assemblies and lint PASS (0 errors); QA SHA recorded in ITERATION_5_SELECTED_RU.md. Current installed QA and running server left unchanged awaiting deployment approval. No working DB migration.

- 22.12.2026 approved QA deployment complete: exact APK SHA installed, isolated server updated, backup verified, original listener unchanged. Real HTTP smoke and partial physical device acceptance, test@test.com restored. See docs/audit/product-quality/ITERATION_5_QA_DEPLOY_RU.md for PASS/NOT_RUN/BLOCKED scope. Receptoria disabled; no working data migration.

## Iteration 6 · H08/H02 × R16/M04.2
- Atomic diary row/receipt (water, activity, sleep) with same-key replay after sleep owner lock and rollback on receipt failure. Android scoped durable pending water queue and confirmed vs pending display; offline cold start/retry behavior covered by targeted JVM tests. No Home changes.
- R16 peer now returns full user-entered nutrition or null, version-bound; actual synthetic ASGI import verified including zero, scaling, owner isolation, exact-once retry, stale preview. 367 unique backend PASS/2 skipped, Android 114 PASS, assembleDebug/lint 0 errors. See docs/audit/product-quality/ITERATION_6_H08_R16_RU.md. Original QA still running, no deployment/migration.

## Iteration 7 H07/H14 + H08 + R09/R10
- Health Connect: login+owner+origin opt-in independent of Android grants, guard direct reads and manual imports; revoke clears previews/stops new sends; per-type permissions. Physical synthetic A/B and actual OS revoke still NOT_RUN; no transfer of actual health data. Widgets/worker use server-only steps and login-scoped local snapshot; in-flight non-HC widget writes remain separate lifecycle caveat.
- Offline records held before receipt retention expires (12 days vs 14), unknown timestamp retained instead of sent; read-only review banner, active-account queue counts and ready-only retry. No automatic deletion or rebinding.
- Receptoria R09/R10 search/favorites/serving recalculation verified with 138 backend, 9 front tests, real signed synthetic browser; M04 7 tests PASS. See docs/audit/product-quality/ITERATION_7_H07_H08_R09_R10_RU.md. Existing QA untouched.

## Iteration 8 H12/H13 + R11/R12
- Real per-metric coverage, adjacent completed UTC windows, explicit missing vs zero, no artificial empty-day counts. Historical comparison fixed recommendation crash and rejects incomplete/nonfinite/reversed input; Android week UI consumes actual coverage, correlation wording neutral. 377 backend PASS incl actual M04, 123 Android PASS, QA assemble/lint 0 errors; new APK built, no install.
- Receptoria read-only actual cooking/timer view with saved state, private owner, server deadlines, no fake controls; 142 backend and 12 front tests PASS plus local signed synthetic browser. See docs/audit/product-quality/ITERATION_8_H12_H13_R11_R12_RU.md. No working DB/QA restart.

## Iteration 9 seasonal appearance
- User-approved optional festive palette/animation controls in Profile, local preferences and preview, decorative Home garland and profile hat. 128 Android JVM PASS, Wi-Fi QA assemble/lint 0 errors. QA backend restarted on new iteration8 API with verified backup; real smoke PASS. Device install interrupted due USB disconnect; physical acceptance pending. See docs/audit/product-quality/ITERATION_9_SEASONAL_QA_RU.md.

## Iteration 9.1 — six-screen garland and centered hat (22.12.2026)
- Device 89e5be56 on reconnect: prior QA SHA E4BEEA2E… installed exactly, launch verified at 12:40; user visually identified off-center hat.
- Common Scaffold top bar for Dashboard, Sleep, Nutrition, Activity, Profile, Community (Timeline). Reserved space below status inset and existing critical banners; no duplication on Dashboard; hidden during immersive activity and on secondary/auth routes. Retain independent toggles, settings, palettes, reduced motion and scope.
- Profile hat resized proportionally and brim centered geometrically, headroom reserved only while enabled; original avatar size/click and standard layout preserved when disabled. Preview uses same centered vector; no theme/API changes.
- QA Gradle JDK 21, testDebugUnitTest / assembleDebug / lintDebug PASS, 128 tests, 0 failures/errors/skips; lint 0 errors, 184 warnings, 14 hints. APK SHA256 BFCB4756F5690F8D0727D3C091B6D49DB40BCC46B32CC217FBF498D0E753F814, 62700843 bytes. QA server healthz OK, not restarted; phone disconnected at final check, install/visual acceptance NOT_RUN. Original checkout and database untouched.
- User is considering accent personalization: recommended optional single chosen accent for nonsemantic colors, keep neutral surfaces/ink buttons and meaning-bearing status thresholds/errors; independent holiday palette. Alternative strict monochrome adds non-color series cues. Wait for choice; no palette change implemented here.
## Iteration 10 — single accent (22.12.2026)
- User approved optional unified accent, not strict monochrome. Profile → Personalization → Single accent: seven named presets, custom six-digit HEX with draft preview and Apply, Classic switch restores existing colors and retains last seed. DataStore device-only; no user-health/database/API changes.
- Shared Material, area/card/hero/chart tokens derive one contrast-adapted hue; neutral light/dark surfaces and black/white navbar retained. Decorative marks on main screens, sleep/activity, food/water, guides, AI, community and achievements covered. Preserve errors, thresholds, blood-pressure series, BMI/menstrual categories, rank/status and map functional colors; separate garland palette. Calendar goal accessibility labels guard absent data.
- Source commit ee51c3f. 131 JVM tests PASS, 47 suites, 0 failures/errors/skips; new pure tests cover HEX and 176 seed/theme role combinations incl extreme colors. QA assemble/lint SUCCESS (0 errors, 184 warnings, 14 hints), Graphify updated 9100 nodes with existing parser limitations. Exact APK 8F30A7F9F6242682FB14D1365A0130021F93C51FBF77A05D0A11ECA84BFB3640, 61720354 bytes.
- QA APK installed with adb install -r Success, remote SHA matched; launch OK. QA healthz status OK; server unchanged, production/original checkout untouched. Device test results recorded separately below.
- Physical QA: BLOCKED (Android lockscreen / NotificationShade; UI hierarchy did not expose known synthetic account). Exact installed APK and launch command verified, no successful logout, settings or diary writes. Visual six-route/hat, custom HEX UI and relaunch persistence NOT_RUN; phone released for user review.

## Iteration 11 — strict monochrome (22.12.2026)
- New independent third color mode (Classic / Single accent / Monochrome) in Profile → Personalization → Color mode. Retains custom seed and legacy setting; atomically persists mode. Grayscale neutral surfaces and four distinct grayscale diary role tones, separate ring order text on dashboard/activity. Other modes unchanged; clinical/status categories and festive settings remain independent. Nutrition/water already labels single-metric charts and macros.
- Source commit 8e9a86e; Android QA JDK21 testDebugUnitTest / assembleDebug / lintDebug PASS, 133 tests in 47 suites (0 failures/errors/skips), lint 0 errors, 184 warnings, 14 hints. Graphify 9113 nodes. APK SHA256 86CCB99A500044D90C23621D74B5A2096748E337A5359B71D27A359935673069, 61720642 bytes.
- ADB install -r Success; exact remote SHA verified, cold start 2343 ms, focus QA, server healthz OK, existing QA server not restarted; no original checkout, user diary, production, push or real sync changes.
- Physical QA: Profile and Color mode row exposed after scroll, QA foreground and unlocked confirmed. Automation could not confirm the sheet/radio selection; no setting changed, no logout/data reads or writes. Mode selection, visual comparison and persistence require user verification; app left open for manual test.
