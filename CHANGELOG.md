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

## Unreleased — Product UI B (22.12.2026)
- Preserved Dashboard untouched; compact default profile and grouped Settings, direct devices and Achievements. Existing import/export in Privacy.
- Community compact working navigation and distinct load/empty/error states; restore Stories rail and preserve create access on error.
- Achievements now two tabs with seven server-defined seasonal ranks; exact thresholds 0/60/120/280/500/680/850. No Master, Legend or Champion; earned points and schema unchanged.
- Device center Health Connect first, real permissions/source/last-session-import status and secondary experimental BLE.
- Meal editor full-screen scrolling, no additional section, delayed close until confirmed save, decimal comma/point including tiny existing values without exponent. Product library and entry method card at bottom of full-screen search, no global nav there.
- Backend 241 passed / 2 skipped; Android 85 passed, assembleDebug and lintDebug 0 errors; separate QA Wi-Fi app installed. Physical acceptance details pending.

- Physical QA uncovered a keyboard-related search header shift. Search field and CTA moved immediately under the header; retested stable IME state on Android 14 (all three visible), Back works and test session preserved. Browse panel unchanged.

## Unreleased — second manual QA refinement (22.12.2026)
- Actual HealthApp auth logo, adaptively larger weekly ring indicators; no other Dashboard structure change.
- Workout API validates chronological/timezone interval, Android note editing preserves avg power, step sync uses the compact chart action; one idempotency key starts before network and continues through queue replay. Explicit absent/zero server steps suppress stale fallback.
- Inline Profile settings, no duplicate achievement row, meaningful weight trends only, isolated profile section updates preserve unrelated manual nutrition/goals. Hide legacy file-transfer UI while preserving policy, account controls and HC.
- User-facing Clubs renamed Channels (wire/API identifiers and prior records unchanged), compact Friends & Channels headers, Community stories hidden without deleting data.
- Proposed explainable cross-factor evidence and single voluntary habit experiment, not implemented.

## Unreleased — third manual QA (22.12.2026)
- Compact analytics/AI/notifications/planner headers; weekly review remains usable when AI brief is unavailable.
- Profile forms and appearance use theme-aligned surfaces, safe top margins, visual previews; duplicate Health tab actions removed.
- Nutrition previous records now accessed and edited in calendar; explicit catalog search uses bounded RU/world fallback; recent submitted queries use chips.
- Band 8 experimental discovery stops within ten seconds without pairing or reading measurements.

## Unreleased — expanded QA iteration 4
- Sleep weekly paging stays browsable for at least 30 days; verified physical swipe both ways; unified old secondary headers and empty workout cover, compact time edit in pill form.
- Guard input and duplicate submit; preserve exact scoped meal payload and replay ID on offline retry; meal row and idempotent response atomic.
- Weekly real trends and zero observed steps; stable analytics run ordering; reject reversed cycle, invalid pills, duplicate polls and blank saved dishes; delete only own feed-post related rows with parent.
- Secure 422 without raw input/exception context; clear 503 for disabled AI, sanitized FatSecret failures and validated inputs, no third-party secrets in responses.
- Expanded HTTP matrix and verified QA APK/server (350 backend, 99 Android; 172/172 HTTP routes; 169 also rejection). No production changes.

## Unreleased — approved UX/PROD iteration 5
- Stable nutrition search/retry/scroll and per-field inputs; sleep interval dates; system notification permission, recoverable profile drafts and truthful weight observation labels.
- Shared reduced motion and error/loading accessibility, safe sheets; no Home reorganization.
- Deterministic owner-scoped recommendation evidence/refusal; optional consented 4-field aggregate wording with only approved A/B choices and fallback.
- M04 default-off integration and explicit owner confirmation/revocation; actual versioned recipe, portion preview and complete-data-only atomic diary import. No unknown-as-zero, no real HealthApp data sent to Receptoria, no production deployment.

## 2026-12-22 Iteration 6
- Atomically save water, activity, sleep and idempotent response; preserve sleep overlap policy.
- Restore pending scoped water from device queue and visibly distinguish unconfirmed versus server totals.
- Add actual R16 cross-service ASGI scenario with complete owner-entered nutrition and stale-version rejection.

## 2026-12-22 Iteration 7
- Separate account/session/endpoint consent for Health Connect; OS grants not sufficient for app reads/imports.
- Safe 12-day automatic diary replay horizon and retained review queue.
- Receptoria actual search+favorites+portion scaling; M04 compatibility verified.

## 2026-12-22 Iteration 8
- Actual diary coverage, completed equal windows and honest missing/zero; historical analytics compare validation.
- Weekly Android measured comparisons, neutral factor wording; no Home redesign.
- Receptoria cooking and timer read-only Mini App.

## 2026-12-22 Iteration 9
- Optional festive appearance, local palette/mode/decoration preferences, no default layout change.

- Seasonal appearance: shared non-overlay strip on all five root tabs and Community; center and proportionally scale avatar cap. Original layout preserved when disabled. Android QA build 128 passing, lint 0 errors.

- Added optional single accent via local personalization, named presets/custom HEX preview, neutral adaptive surfaces, contrast-tested shared color roles across the app; original Classic and festive settings retained. Preserves semantic colors. Android QA 131 PASS, installed exact APK.

- Added independent strict monochrome color mode with grayscale area roles and ring order labels; retains classic and custom accent. 133 Android tests passed; QA installed.

- Combined appearance settings into one three-section sheet. Added guarded local QA data scripts and opt-in instrumented weight history fixture (test only). QA 133 unit tests, lint 0 errors, instrumented test PASS twice; no production changes.

- Appearance: outlined preview cards and single animated accordion; collapsed again after reopening. 133 Android tests passed and exact QA launched; isolated UI test host blocked.

- Replaced splash placeholder with existing HealthApp brand. Added interactive custom color dialog from plus tile, saved custom seed independent of presets. 138 Android tests PASS; exact QA installed and launched.

- Refined palette, real social bottom navigation/story strip/full-screen photo composer, stable first-frame appearance and less layout-intensive shared transitions. 140 tests passed and exact QA installed; performance benchmark pending.

## Iteration 16 — social directory refinement (22.12.2026)
- Shared flat social toolbar: Back, section title, one right action (create post/channel or Privacy). Same theme and 48dp touch targets; no outer header card. Existing bottom navigation and festive strip unchanged.
- Friends: search entry opens existing real debounced search sheet; real incoming requests first, responsive actions below identity; compact friend rows with avatar and profile/overflow removal; weekly challenge after the directory only when data exists. Privacy opens existing sheet. No contacts import, invented recommendations, birthdays, call or chat controls.
- Channels: one scrollable directory with actual search by name/description across memberships and available channels, responsive avatar grid for memberships and flat discovery list with real open/join actions and creation sheet. No fabricated visit history, unread counts or recommendations.

## Iteration 17 — social overlay and post interaction policy (22.12.2026)
- Social navigation overlays full-screen content rather than splitting the background. Lists reserve actual pill height plus system navigation inset as end padding, while the black/white AppBottomNavigation component and main screen are unchanged.
- Personal feed only: real reaction counters in compact emoji chips, separate comments row, author-configured comments and reaction palette at creation (30 supported emoji, 1–7 distinct, empty selection means disabled). Existing comments/reactions preserved. Channel posts still have their existing poll only; do not imply comment/reaction functionality there.
- API settings are additive and validated server-side after visibility/authorization: omitted/null palette preserves prior five defaults, explicit [] disables, old rows retain enabled comments. Feed capabilities distinguish new and older servers. Canonical additive migration 0011_feed_interaction_policy from 7217297a4e06; QA DB is an explicitly unversioned create_all fixture, so the exact migration operations were applied on a rehearsal backup then to QA only, without stamp or resetting databases. Online backup and integrity checks succeeded; all 42 table row counts and existing 4 posts preserved. Original working DB and production untouched.
- QA backend restarted on port 18005 only, healthz dev/database ok. Real authenticated private-fixture HTTP checks verified capability, legacy defaults, disabled interactions, one emoji, disallowed writes, repeat toggling and invalid selection; both temporary posts removed, prior IDs unchanged. Test suite and device checks recorded separately.

## Iteration 18 — channel and friend details (22.12.2026)
- Channel: compact flat toolbar, actual avatar above title, consolidated identity/description/rules, status and participant count, actions in overflow. No pretend cover upload, messages or promotion; real avatar editing remains in settings. Full-width `+ Создать` for members on the feed tab replaces bottom FAB overlapping system navigation. Tabs wrap in narrow layouts.
- Friend profile: flat toolbar, compact actual avatar/name/no duplicate nickname/status and existing real profile fields, no empty oversized card; responsive tabs and existing friend/block actions; read-only post counters remain accurate. Existing private activity/achievement behavior unchanged.
- Both detail routes use the same floating social bottom navigation with end scroll clearance; active tab maps to Friends/Channels, reselect returns to directory, another tab replaces the social stack without destroying the non-social parent. Normal system Back remains original hierarchy. Direct QA/detail entry falls back to replacing only that detail. Seasonal garland and crossfade are shared with other social screens.
- UI-only change; no backend, database or production changes.

## Iteration 19 — channel subpages, segmented friend tabs, create form (22.12.2026)
- The channel default is its feed. Top gear beside overflow is admin-only; membership row shows actual count and opens separate members route for members. Dedicated members page uses flat list of actual avatars, names, roles and existing admin actions. Dedicated admin settings page uses theme fields and actual photo flow. Same social bottom bar, back hierarchy and access gates; channel-scoped state retained across child navigation. No new backend permissions or fake actions.
- Friend profile has three equal-width segments in one row. Selected segment uses theme surface; large fonts/narrow widths use labelled accessible icons rather than wrapping. Existing content and privacy are unchanged.
- New channel is full-screen, with safeDrawing/IME padding, compact toolbar and 72dp circular photo control with real gallery/camera menu, selected photo and remove action. Removed promo blocks and duplicate preview. Name 3–128; description/rules optional, existing data upload/create path retained. Creation pending/error state remains in form until success; no automatic create when choosing media. Real channel avatar uses first Unicode letter of name (or ? if no alphabetic character) if no image/failed load; handles punctuation and non-Latin titles.
- UI-only source change, QA backend/database remain intact.

## Iteration 20 — dashboard, own social profile, dated nutrition, map and haptics (22.12.2026)
- Main screen order: greeting/balance/wellbeing, four diary tiles and week, four equal quick links (AI / Community, Review / Factors), personalised recommendations and existing additional sections. Removed requested daytime caption and Sleep/Nutrition/Activity subtitles; only Sleep has centered title. No existing diary functions removed.
- Fourth social tab «Профиль» is the authenticated current account's public-facing projection; same server account, owner/origin verified across request, existing friend visibility/privacy, achievements/workouts/posts and inline existing composer with real publish/settings. Refresh from AppRefreshBus; profile photo update/delete triggers actual owner-only social image revision and re-read. No second profile store.
- Nutrition weeks select exact nonfuture date with real meals/nutrients/water. Month preview does not select diary; its edit action opens chosen day with all meal categories expanded. Selected-day meal and water edits preserve date/source; newly entered prior meals use disclosed slot time (08/13/16/19), new water current clock on chosen date; existing timestamps preserved. Offline queued water retains explicit timestamp; pending shown separately. Unknown nutrient data and capped history are not shown as confirmed zero. No new backend endpoint or migration.
- Workout map: CARTO key absent in original and isolated local configs. No unauthenticated watermark tile request or new location disclosure; local GPS route schematic without basemap and honest status, no fabricated coordinates. Authenticated CARTO mode requires valid owner-provided key configured locally; official https://carto.com/basemaps/apikey/; no external location request tested. Existing tracking preserved. Numeric distance/kcal wheels and ring controls receive system-respecting discrete ticks only on real user changes; existing sleep/water haptics unchanged.

## Iteration 21 — OpenFreeMap opt-in workout map (22.12.2026)
- User approved new provider and QA. Replaced legacy key-dependent CARTO/osmdroid rendering with native MapLibre Android OpenGL 13.0.2 (compatible Kotlin 2.0.21/OkHttp 4.12), public OpenFreeMap Liberty/Dark styles. Existing GPS tracking remains independent and works locally without any map tiles. Old build key/config/dependency removed; no paid integration or registration.
- Default local schematic: top map icon requests explicit per-workout opt-in with disclosure of IP/visible-area tile requests and provider privacy link. On consent and valid position only, mounts network map; turning off destroys view, cancels requests, returns recorded route schematic. Invalid/unknown/polar fix, render timeout or network/style failures safely use local schematic. Dedicated unauthenticated HTTPS GET client allows only tiles.openfreemap.org, no redirects/auth/cookies/referrer, unique app User-Agent. No tile prefetch, no bulk/offline downloads, no GPS-history/identifier upload; line and marker GeoJSON local. Required visible attribution and clickable information, no paid key. Public service as-is/no SLA; see https://openfreemap.org/tos/ and https://openfreemap.org/privacy/.
- QA-only preview route uses fixed public synthetic Moscow coordinates and route, no GPS or workout service. One public synthetic vector tile HTTP 200 on desktop (0.50s) plus styles/TileJSON verified, no personal position. Real device render/disable and exact regression results tracked separately.

## Iteration 22 — unified dated nutrition and private social profile editor (22.12.2026)
- Centered the Nutrition and Activity titles with the existing Sleep header option; icon/navigation and other tabs preserved.
- Historical Nutrition replaces the compact totals with the same calorie remainder/ring/macronutrient bars and water drop/volume/progress components used today. Values are from the selected date, comparison uses visibly labeled current goals (no invented historical goals), missing/capped data stays unknown, and offline/date-specific editing is preserved. Removed the long new-record timing caption, not the timestamp logic. Water record edit/delete remains available separately; today retains queue/age/rejection notices.
- Own social profile hides only self friendship status, retains permitted age, and opens an owner-only editor with common social header/theme/garland and existing real profile fields and gallery avatar. The editor uses the same ProfileEditViewModel personal-save path (no parallel account storage, health fields stay private). Initial load failure cannot enable saving. Ordinary Profile reloads on safe reentry and no longer contains Community shortcuts; community access remains on Dashboard.
- Android-only; QA backend/database, original checkout and production untouched. Exact regression and physical results: docs/audit/product-quality/ITERATION_22_NUTRITION_PROFILE_QA.md.

## Iteration 23 — decimal portion input and recommendation cards (22.12.2026)
- The catalog portion composer uses an ordinary decimal numeric keyboard instead of the multiplier slider. Explicit mass-based serving with confirmed grams uses actual grams (100 g at 340 kcal/100 g → 160 g → 544 kcal); named pieces, servings and volume without verified mass retain count. Existing actual accepted multiplier range 0.25–4 is displayed as real units (25–400 g for 100 g), rather than silently clamping; decimal dot/comma accepted and invalid/empty/zero/out-of-range input blocks Add and stale nutrition preview. Existing date, quantity/macronutrient calculation, favorite and offline logic preserved. Compact product and actual portion KBJU cards, primary action below scrolling content above IME, existing saved-dish gram fields use numeric keyboard.
- Shared recommendation card translates Meals, Correlation, State and other known categories; uses a theme-contrast priority chip, separates full server description (observation) and action, never substitutes clipped personalized_tip when full fields exist. Compact Dashboard folds long observations into an explicit expand action; full recommendations show evidence and action with no arbitrary truncation. No new health inference or altered backend logic.
- Android-only; existing QA backend/database remain intact. Verification: docs/audit/product-quality/ITERATION_23_PORTION_RECOMMENDATION_QA.md.

## Iteration 24 — catalog cohesion, workout map preference and real reachability (22.12.2026)
- Shared flat ArrowBack header across add/search/library/custom/macro completion, scanner and dish builder/application. Compact grouped recent/catalog/Favorites/My Foods/My Dishes rows with genuine nutrition data and empty/loading/error states; library row remains above Search/Barcode/Camera. My Dishes root uses real header plus, no redundant hero or overlapping FAB; add/edit/duplicate preserved and delete explicitly confirmed. Preserve selected diary date/slot across library and back via existing saveable state and current write path. No catalog provider/diary API change.
- First live workout offers a non-modal, explicit OpenFreeMap opt-in (IP and viewport disclosure, privacy link), allows local Start/decline without online map, remembers choice only for exact authenticated login generation, owner and API origin. After opt-in automatically renders when valid GPS fix exists; persistent off/revocation immediately stops map, failures keep local schematic; save failure is shown with retry. OS-authorized local preview/recording remain independent of provider. Required clickable attribution moved under goal or active workout controls above navigation, no top overlay. QA synthetic preview has independent manual opt-in, not real account preference.
- Removed only the extra privacy explanatory paragraph from own social profile editor; personal fields and server/privacy logic unchanged.
- Dashboard cached bootstrap is unknown reachability, not offline. Direct hydration/activity/meal/calendar results establish reachability; one verified successful response clears false offline even for empty data, all confirmed connection errors with retained data show the actual single offline warning; auth/other errors use ordinary failure UI, partial failed diary retains prior known values and clear partial warning. Cancel previous refresh to avoid stale results. No extra probes or backend changes.
- QA verification tracked: docs/audit/product-quality/ITERATION_24_CATALOG_MAP_REACHABILITY_QA.md.

## Iteration 25 — compact weekly review (22.12.2026)
- Centered the title in the pinned compact header using the existing ScreenHeader centering; Back stays on the left, decorative badge omitted to reserve room. Other feature headers unchanged.
- Removed the four user-selected captions (header subtitle, story basis, averages explanation, UTC/minimum-coverage paragraph). Retained exact period labels, recorded-day coverage, logged-food metric label, unavailable/insufficient-data states and non-medical disclaimer. No analytics, API or data changes.
- Verification: docs/audit/product-quality/ITERATION_25_WEEKLY_REVIEW_QA.md.

## Iteration 26 — analytics, meal diary, achievements and seasonal settings polish (22.12.2026)
- Centered the Connections title and removed the two requested captions and evidence-expansion button. Kept observed factor descriptions, actual group counts/values, proof line, confidence and experiment actions; no causal assertions or calculation changes. The shared formatter translates score_1_10 (including the legacy double underscore variant) to a ten-point scale in comparison cells, proof strings and recommendation evidence/consent display; requests keep their canonical unit. Known measurement units are localized and unknown codes are not shown as units.
- Empty meal slots no longer show redundant add prompts; the plus action and actual populated summaries/entries remain. Removed the separate season rank thresholds card, not the current rank or progress. Rewards/Tournaments now use two equal-weight, themed accessible segments. Holiday palette and mode radio controls are on the right, with full-row selection and settings unchanged.
- Verification: docs/audit/product-quality/ITERATION_26_ANALYTICS_MEAL_ACHIEVEMENTS_QA.md.

## Iteration 27 — identity onboarding and personal meal planning (22.12.2026)
- Keep sign-in, email verification, password recovery and existing profile identity API; registration asks only credentials, legal acceptance and primary identity/avatar/date of birth/sex/growth/weight. Optional avatar only after account creation. Food choices and allergies belong in the nutrition planner, not registration.
- Nutrition opens a server-persisted separate ten-step questionnaire: diet, restrictions/allergies, exclusions, cuisines, skill, equipment, meals, time, priorities and actual existing goal summary. New endpoint stores an owner-only snapshot and retains legacy profile constraints. Edits replace only that snapshot; no guessed calorie goals or new external AI calls.
- Personal planning must reference real recipes and distinct dates/slots, not food already eaten. Persist manual assignments, scaled ingredient information, unknown quantities, actual recipe steps and optional real media. Grocery list is derived from planned entries and shared only via explicit system chooser. A missing video is not invented; timers follow actual known duration or explicit user input.
- Receptoria remains recipe owner, voluntary link is the only access boundary, owner cookbook list is read-only and existing diary-import flags stay disabled. No health preferences or allergy records are exported to Receptoria. No claim of certified allergy/religious-diet safety. M04 remains off on the general QA backend pending real bot/domain acceptance.

## Iteration 28 — questionnaire control polish and local QA AI (22.12.2026)
- Questionnaire: single-answer full-card highlight (last user correction), individual diet help, full-width restriction/equipment checkboxes and meal-slot switches, mutual thumb ratings per cuisine, more local food suggestions with expandable pinned search/custom exclusion before Continue, skill labels/descriptions and discrete priority sliders; segmented progress. Control selection remains backed by the existing snapshot, min two slots and no-equipment/cuisine exclusion rules.
- Review and saved summary: nine labeled editable rows with pencil. Targeted edits return to review and are not written until final confirmation. After real server save, animate confirmation and fetch actual catalog; show true/unknown/zero matches, retry without resaving, no fake percentage or invented nutrition. Existing goal values/real zero preserved. Reduced motion respected.
- Enabled local AI on QA only: Ollama loopback `qwen2.5:14b` for text and `qwen3-vl:latest` for vision, no external/cloud provider or key. Exact tag readiness fixed, weekly failure gains retry. Model smoke on synthetic records returned actual `source=llm` through weekly-brief and chat; no personal records read. Fallback on QA stays explicitly labeled. Original backend/DB, production and Receptoria unchanged.
- Full report: docs/audit/product-quality/ITERATION_28_QUESTIONNAIRE_LOCAL_AI_QA.md.


- Iteration 29: direct calendar-first meal planning, 14-day write window, explicit recipe categories and filters, three verified locally bundled photos, animated full-width Week/Cooking/Shopping tabs, minimal questionnaire selection and expandable allergen/exclusion search. Existing plan/diary separation and saved preferences retained.


- Iteration 30: Plan / Shopping / Cooking; owner-created recipes with actual steps, per-recipe ingredient selection and persistent shopping basket (manual edit/remove/share), pinned actions and step timer; strict actual ingredient checks and dismissible Telegram banner. Preserved planned and consumed food distinction.


- Iteration 31: unified cooking header and shared recipe card with actual planned versus catalog serving amounts; compact identity remains during guided steps.


- Iteration 32: pasted recipe → local AI draft → manual confirmation, optional private serving photo (owner-only storage and display), curated 41 recipes + explicit cuisine filters, cleaner meal slot card, direct user-provided ReceptoriaBot link, duplicate ordinary profile preferences entry removed. No external model or automatic recipe save.


- Iteration 33: consistent HealthApp small/large notification branding, six Android launcher widgets, actual current-day observed metrics and pending water, bounded session-scoped quick logging, authenticated external screen navigation, wearable cache scope cleanup.

- Iteration 34: registration sex icons and profile-style numeric wheels; corrected empty-meal transport handling rather than suppressing real diary failures.
