# HealthApp V5.0 — ordered backlog

- [x] Confirm exact v4.3.14 baseline and isolate branch.
- [x] Audit network, Health Connect, catalog and wearables.
- [x] LAN backend launcher: opt-in private host, port check and side-effect-free readiness check.
- [x] HA-V5-04 Android: safe interactive server selection, blocked when authenticated or pending writes; origin-guarded auth and health check; unit/debug/resource checks and install PASS.
- [ ] HA-V5-04 manual UI sign-in and USB acceptance; V5-05 persistent session/default origin binding.
- [x] HA-V5-02 first slice: no new synthetic step walks, steps-only permission and calendar history, stable versioned manual steps API, linked analytics.
- [ ] HA-V5-02 remaining: real device grants/acceptance; other Android record types use stable IDs; deletion/change-token/offline/background sync and complete diagnostics.
- [x] HA-V5-01 first catalog slice: OFF cache/rate guard, real null/zero fields, local search, GTIN dedup, bounded pages and explicit external search, targeted tests.
- [ ] HA-V5-01 extended nutrients and unit model, USDA fallback after license mapping, server-shared cache/rate limit, Android full pagination, repeat live API acceptance.
- [x] HA-V5-03 first slice: Health Connect setup guidance, app-source diagnostics and experimental BLE labeling.
- [ ] HA-V5-03 physical Mi Band model/firmware and writer verification; additional devices based on measured support.
- [x] HA-V5-05 first slice: restored verified migration graph, scoped offline replay and new JWT session origins, safe logs and WebSocket header, backend/Android regression.
- [ ] HA-V5-05 remaining: authorized real database upgrade, legacy queue recovery UX/scope migration, initial-to-queued idempotency reuse, PostgreSQL runtime and index/performance audit, device E2E.

## V5.1 - completed / remaining
- [x] Stable Health Connect SDK record upsert path, partial grants, 30-day manual history, UTC/date validation, known legacy collision policy, historical analytics regression.
- [ ] Android persistent per-owner/device/origin change tokens, explicit deletions/reconciliation, permission expiry/history extension and background sync; do not infer deletions from absence in a snapshot.
- [x] Wearable author-application labels and setup/compatibility matrix.
- [x] Actual HC step/distance/calorie import and retry, live and calendar equality; real model/firmware not inferred.
- [ ] Physical documented model/firmware and sleep/exercise support with available source records.
- [x] Catalogue RU search ranking; Android pagination, retry/dedup, portion/source snapshot, backend end-to-end creation/update/delete tests; provider comparison.
- [ ] Physical nutrition device flow and live Russian product coverage/429 tests; optional USDA/FatSecret only after terms and coverage accepted.
- [x] Strict migration rehearsal, safe SQLite backup/restore procedure, shared owner-lock and isolated PostgreSQL race.
- [ ] Resolve existing social FKs without data loss, then separately authorize working SQLite migration; full PostgreSQL production schema/runtime acceptance still pending.
- [x] Inventory 35 routes, nested navigation, two source-backed accessibility fixes.
- [ ] Complete physical UI acceptance of all states/themes, tiny/large font, dialogs, screenshots before/after, real device permissions; no visual acceptance inferred from source.
- [ ] Publish only after explicit approval and closure of release blocking checks.

## Product Quality audit — approved UI package B
- [x] Audit of screen routes, UX, backend/security/performance, nine competitors; approval register and visual prototypes under docs/audit/product-quality.
- [x] User approved UI-002/003/004/005/007/008/010 B with corrections; explicitly keep Dashboard. Implementation and automated regression complete; QA APK built/installed, ranks endpoint verified.
- [ ] Physical acceptance incl. normal navigation, large-font/IME, light/dark, TalkBack, editor/save/failure and real wearable source/model. Do not equate QA route smoke with every action passing.
- [ ] Unapproved UI-006 Weight, UI-009 Run, NAV-001/002, DATA-001/002, broader legacy UI/animation/performance/security; retain findings and wait for individual decisions. No working DB migration pending orphan resolution.

## Second manual QA iteration
- [x] API workout CRUD and interval guards, note-only avg_power_w preservation, same initial/retry key, measured-zero/explicit no-data precedence; owned resources tested.
- [x] Logo and responsive week rings, Activity compact actions, Profile/Weight, Channels terminology/Friends compact headers; file transfer and stories hidden from UI only.
- [ ] Extend Activity chart server observations across imported 30-day range, make workout record and idempotency receipt transactionally consistent, test actual timeout/replay on isolated Android.
- [ ] Health Connect is device permission, not per-account consent: on account switch a granted device can still display live steps. Add explicit scoped source identity/consent before displaying or transferring measurements across account change; no automatic import; verify cross-account privacy on real device. Actual watched model/firmware and writer app needed for compatibility.
- [ ] Product direction: fix missing-vs-absent exposure and robust statistics first; approve one observation→evidence→optional habit check prototype before implementation. Continue actual device, font/theme, full E2E and release gates.

## Third manual QA iteration
- [x] Unified five legacy screens and profile forms/appearance, removed duplicated health actions.
- [x] Weekly deterministic results independent of optional LLM failure; previous food entries editable via calendar; compact recent explicit search and RU/world fallback.
- [x] Passive Xiaomi Band 8 BLE discovery, clear permission/timeout/empty/error result; Android and backend regression.
- [ ] Physical QA of all 11 screenshots, IME/narrow layout, themes, existing calendar history edit and non-destructive delete confirmation, search result count via live provider (currently intermittent 503).
- [ ] Verify Band 8 visibility with Mi Fitness paired; explicit authorized authenticated compatibility tests only after discovery. No measurements/sync claimed.

## Fourth expanded QA iteration
- [x] Reproduced and verified sleep week swipe fix on Android; aligned legacy compact headers; fixed pill time layout.
- [x] Real 172/172 HTTP operation coverage; 169 positive + negative, public three no input; full backend 350/2 skip and Android 99/0 failures, lint/assemble.
- [x] Atomic meal record+receipt and exact scoped offline payload, form validation/false offline message, 422 redaction, deterministic trends/order, feed deletion dependents, poll/cycle/pill guards, AI/FatSecret degraded error handling.
- [x] Final QA server/app updated, synthetic meal/sleep/water persistence, passive Band 8 scan auto-stop, test session restored.
- [ ] Remaining physical acceptance: each route and field (full positive/negative, journal reread, offline reconnect, empty/large font/dark/TalkBack, local-only camera/barcode/pills/fasting; actual provider, device permissions). Live BLE visibility/authorized sync, actual HC-source account consent. See explicit NOT_RUN entries in ITERATION_4_DEVICE_QA.md.
- [ ] Historical FK orphans still block real DB upgrade; new feed deletion no longer creates dependent orphans. Activity/hydration row/receipt atomicity, production PostgreSQL concurrency and measured data validation still separate. Retain backup/migration approval gate.
- [ ] Review 15 small UX and 15 strategic suggestions; prioritize data integrity/trust, then evidence-first user insights. Do not silently change agreed Home or M04 contract.

## Iteration 5 — approved eleven items
- [x] UX-04,05,07,09,12,13,14 implemented and Android automated regression.
- [x] PROD-05 deterministic recommendation evidence and refusal; separate confirmation for optional AI wording, restricted preapproved variants, mock tests.
- [x] PROD-14 focused common visual/accessibility/reduced-motion slice; normal motion/main layout unchanged.
- [x] PROD-11/12 local implementation M04 contract, owner/consent/revoke/read-only/portion preview, verified synthetic complete-nutrition idempotent diary path; actual cross peer no sockets.
- [ ] Physical acceptance for selected UX and secondary styles with dark/light, reduced motion, narrow width, enlarged font, keyboard; update QA only after user approval.
- [ ] Separate M04.1 staging acceptance (real Telegram, verified HTTPS App Links, actual fresh sign-in and revoke) before enabling integration; R16 provenance/complete nutrition before M04.3 enable. No real recipe import from today’s unknown macros.
- [ ] Existing privacy, HC/physical Band 8, offline water and working DB orphans/migration release blockers unchanged.

- [x] Iteration 5 QA deployment with backup and smoke, user account restored. Remaining full on-device cases still open: OFF retry/search scroll, overnight dates, save recovery, notification permission, recommendation evidence, visual matrix. See ITERATION_5_QA_DEPLOY_RU.md.

## Iteration 6
- [x] Atomic receipt/row for activity, hydration and sleep, SQLite concurrency and failure tests.
- [x] Nutrition water pending state persisted and separated from confirmed total; scoped regression, same key/body.
- [x] M04.2 actual Receptoria peer returns complete owner-authored nutrition and synthetic import succeeds; no live enable.
- [ ] Physical offline 250 ml from Nutrition, relaunch, real reconnect/retry; PostgreSQL concurrency, receipts retained only 14 days, derived analytics post-commit recovery.
- [ ] Actual Receptoria Telegram/Android staging gate and R16 verified ingredient database/automatic calculation; original working DB migration and previous wearable/HC criteria remain open.

## Iteration 7
- [x] H07 app-specific session/origin consent and central reader/import guards; direct HC preview and new wearable/widget export protections.
- [x] H08 stale/unknown-age diary actions retained, no automatic send beyond 12d, review feedback and active scope counts.
- [x] R09/R10 search/favorites/portions on real Receptoria API; no M04 drift.
- [ ] Physical HC Toolbox synthetic A/B, denied/partial type permissions, mid-read/revoke/switch, Widget/Wear lifecycle and real offline reconnect. Long-clock-change risk and individual conflict resolution remain; existing DB/FK and production/staging gates unchanged.

## Iteration 8
- [x] H12 measured diary coverage and equal-window comparisons; incomplete snapshots and input errors handled without 500/fake zero. Weekly UI and noncausal wording.
- [x] R11/R12 read-only actual cooking steps/timers with server clock and visible refresh. Shared mutation/actual Telegram staging remain separate.
- [ ] Physical analytics acceptance, timezone-personal boundaries, PostgreSQL, prior H07/H08/wearable/release blockers; legacy health scores and correlation evidence still separate.

- [x] Iteration 9 seasonal customizable local decoration source and tests; QA backend updated + smoke.
- [ ] Install QA SHA E4BEEA2E... on connected Android, physical visual/persistence/disable and HC gate smoke; no actual HC/BLE transfers.

- [x] Iteration 9.1 six-route seasonal strip, center proportional profile hat; Android regression and lint PASS.
- [ ] Install QA SHA BFCB4756... and confirm six routes, dark/light, preview, setting toggles, proportions and actual avatar photo; user reviewing. Optional single-accent/strict monochrome design awaits choice.

- [x] Iteration 10 single accent and contrast tests; QA exact APK 8F30A7F9... installed without data clear.
- [ ] Physical acceptance: unlock Android and verify preset/custom invalid+valid HEX, persistence after restart, reset classic, six-route garland/hat geometry, contrast in dark/light; no actual Health Connect/BLE import.

- [x] Iteration 11 third independent strict monochrome mode, contrast/regression tests, exact QA APK 86CCB99A... installed and launched.
- [ ] Physical select/return between three modes, grayscale chart/legend and persistence after restart; user manual acceptance pending. Actual device data/sync unchanged.

- [x] Iteration 12 appearance hub, 30 completed synthetic days, QA social demo, two inactive pills, 8 local weight dates; API calendar/overview, real rebuild and idempotency verified.
- [ ] Physical appearance and weekly/social screens manual review; fix historical diary write summary invalidation/coverage and inspect state score scale; historical weekly picker, per-account pill adherence/historical logging. New demo profile registration only with verified local mail-disabled flow; two existing synthetic peers used.

- [x] Iteration 13 theme and chart preview cards, appearance accordion, animated dismiss, QA installed.
- [ ] Physical manual verification of accordion, preview layout and reduced motion; run compiled Compose test when UI test activity can launch reliably.

- [x] Iteration 14 splash brand and custom color visual picker, pure HSV/persistence regression; QA installed.
- [ ] Physical palette select/cancel/apply/reopen, preset switching and rotation/keyboard manual review.

- [x] Iteration 15 shared draw-layer entrance/stable first appearance; compact palette and all three social root tabs, real story strip and full-screen composer. 140 unit tests + partial physical smoke PASS.
- [ ] Controlled identical-route frame timing/startup benchmark, all screen/swipe/gesture/large-font/dark/reduced-motion visual matrix, individual story viewer and actual composer upload with synthetic media, media owner ACL. Consider session-scoped shared social tab state to avoid refetch during rapid switches; optional persistent multi-draft and video support separately.

- [x] Iteration 16 social directory refinement: shared compact toolbar, real friends and channels directories, existing privacy/search and create actions retained.

- [x] Iteration 17 personal post settings API and transparent social bar; channel reactions/comments remain separate backlog item (new server implementation required).

- [x] Iteration 18: channel and friend detail UI plus social navigation and stack policy regression tests.

- [x] Iteration 19: channel members/settings routes, single-row friend tabs, safe new-channel form and alphabetic avatar fallback.

- [x] Iteration 20: dashboard layout, own social profile, dated food/water UI, haptic selectors and honest map fallback.
- [x] Selected OpenFreeMap + MapLibre, user approved public online mode. No CARTO key required.

- [ ] Production map readiness: verify real GPS workout, device/network failure behavior, provider availability without VPN, data disclosure policy and capacity; no SLA for free public maps. Optional offline tile download not implemented.

- [x] Iteration 22: shared dated nutrition cards, centered headers, private editor shared with ordinary profile, remove duplicate profile community entry.
- [ ] Physical acceptance: editable profile save and cross-view refresh with disposable account, dated nutrition empty/partial data and past-date edit/queue behavior.

- [x] Iteration 23: portion numpad and shared recommendation presentation, full evidence/action.
- [ ] Verify and broaden actual portion multiplier/mass limits for tiny/large foods end-to-end (legacy 0.25–4× retained; no silent clamp).

- [x] Iteration 24: shared food flows, map consent/credits position, remove profile caption, reachability fix.
- [ ] Physical acceptance: full catalog/forms under keyboard/safe insets, historical library route and date save with disposable fixture, real connection failures/recovery, actual GPS workout after remembered consent and revoke/reopen; no production/real-data tests yet.

- [x] Iteration 25: remove four weekly review captions, center the pinned title; QA APK installed.
- [ ] Physical acceptance: weekly review layout on a confirmed synthetic account; no inspection of personal analytics.

- [x] Iteration 26: Connections copy and units, meal slot placeholders, achievement segments/rank card, right-aligned holiday selection.
- [ ] Physical acceptance: populated/empty meal slot, Connections cards, both achievement segments and holiday palettes on a verified synthetic account.

- [x] Iteration 27: primary registration, ten-step persisted questionnaire, local recipes and manual weekly planning + shopping share, read-only M04 cookbook list and stored videos; QA backend and APK updated.
- [ ] Physical acceptance on verified synthetic account: registration/email/optional avatar, questionnaire edits/invalid input and retry, dated menu/portion replacement and removal, shopping share, timer and actual Telegram staging link/revoke. No actual user inspection.
- [ ] Extend validated recipe corpus, optional video sources, documented nutrition and evidence-based ranking for actual preferences; preferred-slot guidance, background timer control. No guessed values or allergy guarantees. Bot menu/shopping sync and real Telegram staging remain explicit separate controls.

- [x] Iteration 28: refined questionnaire, direct review edits, true post-save catalog check, local Ollama QA and weekly retry.
- [ ] Physical acceptance on synthetic account, keyboard/insets and large-font contrast of all 10 steps; real photo food recognition nutrition accuracy, long sessions/streaming, model contention and genuine allergy-safe recommendations remain separate verification.


- [x] Iteration 29: weekly-first meal plan, explicit category filter and 14-day future horizon; neutral questionnaire, inline chips, expandable searches; three verified photos.
- [ ] Physical acceptance of direct planner, swipe, slot filter, preferences re-entry, date boundary, shopping/cooking and revised questionnaire on synthetic identity; remaining eight verified recipe images and larger diverse corpus.


- [x] Iteration 30: owner personal recipe creation, persistent basket + selection, guided step cooking, tabs and strict verifiable recipe preference filter.
- [ ] Physical acceptance on synthetic account; expand curated corpus, user recipe editing/deletion/creation idempotency/photo upload, background timers, official configured bot direct URL and staging link. Existing photo coverage 3/11; unknown allergy/certification not guaranteed.


- [x] Iteration 32: 41 curated recipes, local AI text draft, optional private photo per personal recipe, direct Telegram, coherent meal card and profile cleanup. QA-only migration verified.
- [ ] Physical acceptance on synthetic account: paste data/AI timeout/manual correction, photo orientation/retry/privacy/scope, direct Telegram; additional verified catalog photos and personal recipe post-save edit/delete.


- [x] Iteration 33: HealthApp notification branding, six launcher widgets and safe actual snapshot/quick logging/route handling.
- [ ] Physical launcher and notification appearance, sizes, day rollover, authenticated cold/warm routes and quick water retry on synthetic owner; Wear companion marker/peer cleanup remains unverified. Further custom accent support can be evaluated separately.

- [x] Iteration 34: registration wheels and false empty-meal dashboard error; regression coverage for null, populated, HTTP error and malformed response.
- [ ] Physical acceptance of the updated registration controls on a synthetic account. Unused activity/today nullable Retrofit transport has analogous latent issue; address before use.
