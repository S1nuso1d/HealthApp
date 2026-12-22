# Decisions

## V5-001 — preserve baseline
Use separate worktree from confirmed v4.3.14. Do not change original checkout, user files, or main.

## V5-002 — narrow LAN bind
Default loopback for USB/emulator. Bind only the explicitly selected host on a Windows Private connection in LAN mode, rather than automatically opening all interfaces (0.0.0.0). Both workflows remain available; changing modes requires restarting launcher. No firewall changes automatically. Never use public HTTP or production secrets with this dev launcher.

## V5-003 — physical checks
No device support, health sensor accuracy or LAN acceptance claims unless confirmed physically. Preserve existing records and avoid loading user's measurements for diagnostic tests.

## V5-004 — migrations
Keep two historical chains intact until their compatibility has been proven on isolated databases. No stamp, destructive reset or production migration.

The compatibility check passed on fresh, both historical starting revisions and a disposable copy of the actual SQLite. Restore code only in V5; don't apply to the working DB until approved maintenance.

## V5.1-001 - identity and legacy data preservation
Preserve original/manual health records. Only adopt a unique exact previous HC row; reject ambiguous collisions. Never generate workouts or quantities to fill missing observations. Normalize raw timestamps to UTC before SQLite writes, reject future measurement intervals and distant future revisions.

## V5.1-002 - delete and permission safety
Backend supports explicit tombstones. Android manual snapshots are upserts only until durable scoped change-token state is implemented and verified. Do not equate inaccessible, revoked, missing or out-of-window records with deletion. Background uploads remain disabled.

## V5.1-003 - migration stop condition
Existing working SQLite contains two orphaned community relationships. Preserve data and block strict rehearsal/actual upgrade until parent recovery or an approved retention/quarantine policy. Do not stamp, delete or disable FK checks to make migration appear successful.

## V5.1-004 - physical compatibility evidence
Contributor application identity is not a hardware model. Report documented Health Connect export separately from real-device acceptance. Separate QA app ID and disposable database permit visual test without altering the installed user's application.

## V5.1-005 — individually approved UI B, no dashboard rewrite
On 22 December 2026 the user approved Profile, Community, Achievements, Device Center, meal editor/search, and Settings B with corrections. Dashboard/Weight/Run are outside this change, as are the larger navigation and architecture proposals. Reuse existing theme/components/routes and preserve all diary records. Consent and API data export remain the user's actions; moving the existing export service to DataPrivacyViewModel does not change content or automatically share data. The meal input layout follows the user's five reference crops; the bottom segment and method card are inside the full-screen dialog, not the global bottom bar.

## V5.1-006 — seasonal ranks, no data migration
Seven values: bronze=0, bronze_ii=60, silver=120, gold=280, platinum=500, sapphire=680, diamond=850. No Master, Legend or Champion. Rank is computed from current season points, not historical stored points; no achievement point rule or stored earned value changes. Rank list is read from existing API. Old running test backend needs a separate restart for the new definitions to appear.

## V5.1-007 — second manual QA scope
User approved larger week rings but not Dashboard recomposition, actual provided logo in authentication, compact Activity sync/removal of duplicate import, weight trend only meaningful, inline profile settings, removal of duplicated/unused UI transfer and stories, channel terminology. Historical data, routes/contracts/internal club identifiers, main/production and schema stay untouched. Keep privacy/account deletion/permissions because health data and app-store requirements. Product analytics concept is proposal only; do not implement new inference/LLM behavior until scoped approval.

## V5.1-ThirdQA — honest partial results
Do not fail real weekly analytics when optional AI fails. Keep existing food records and move access into calendar rather than removing data. External product lookup remains explicit, no fabricated results on provider outage. Xiaomi Band 8 BLE starts with passive discovery; do not infer compatibility or transfer measurements from a visible name, require separately verified authorized pairing.

## V5.1-QA4 — test evidence and data integrity
Every registered HTTP operation recorded a successful TestClient request; 169 also returned 4xx. Public status GETs without input are success-only. Actual Android route and form coverage is separate; tests, mocked provider, physical evidence and NOT_RUN must not be conflated. Preserve active QA data and signing key during confirmed QA updates; never mutate production or original checkout. Meal receipt is atomic and scoped; failure with unknown outcome warns rather than claiming success. Fix creation of new feed orphans with scoped cleanup, do not delete or migrate existing working DB without separate authorization. Band visibility does not prove pairing, model or import.

## V5.1-IT5 — staged privacy-first product updates
Approved nine HealthApp UX/product items implemented without main layout redesign. AI phrasing optional with per-request explicit shown aggregate confirmation and validated A/B output; never free-form invented data. M04 consent has one source of truth; random encrypted opaque ref prevents SQLite numeric ID reuse inheritance. Both services default off; stage read-only acceptance before issuing import flag. Incomplete nutrition is blocked rather than silently counting unknown as zero. Isolated Receptoria clone reproduces selected pre-existing dirty source in separate baseline commit, then M04 alone; original not changed. No deployment, working migration or real device linking without separate permission.

- Iteration 6: keep diary data and its replay receipt in the same transaction, derive analytics afterwards; no global receipt retention redesign. Device pending water is not added into confirmed totals, preventing display of a duplicate during lost-response races. Real-stage flags for Receptoria remain off.

- Iteration 7: Health Connect opt-in is bound to the login generation and API origin, not inherited from OS grant; new login/revoke invalidates old reads. Never publish direct device steps to widgets or wear snapshots. Receipt lifetime remains 14 days; queue auto replay restricted to a conservative 12-day age, unknown/expired actions retained for manual verification, not deleted or regenerated.

- Iteration 8: legacy overview today-inclusive, comparison separately two completed equal UTC windows, threshold max(2,ceil(days/2)). Only owner observed records count, no empty summary or partial calories as daily total. Mini App read-only cooking status; bot remains sole writer for timer controls.

- Iteration 22: one private owner profile editor across app and community, only existing personal-save payload; no second account store or public demographic fields. Historical Nutrition reuses today design, compares only against explicitly identified current goals, keeps selected-date record totals and unknown coverage distinct.

- Iteration 24: map choice persisted per login generation, owner and API origin with explicit consent and local fallback; no blanket grant or shared provider data. Cached initial dashboard isn't connectivity evidence; distinguish unknown, reachable, offline and other load errors.

- Iteration 25: simplify weekly review copy only; keep observed-record coverage, period labels, logged-food metric, evidence gating and insufficiency notices. Centered compact header is opt-in; no redesign of other feature headers.

- Iteration 26: localized analytics units at presentation only (legacy proof strings included); canonical API inputs preserved. Removed redundant captions and rank thresholds card without changing actual scoring, confidence, rank or festive selection logic.

- Iteration 27: preferences and planned weekly meals are HealthApp-owned, distinct from consumed diary. Dedicated owner-scoped snapshots and additive migrations, no direct Receptoria DB or new external health-data transmission; linked cookbook read is consent-bound. Legacy allergy/vegetarian constraints remain; no false safety or invented videos.

- Iteration 28: use actual catalog verification after saved preferences; no artificial delay/AI-generated meal plan. Local Ollama is enabled only on QA with exact installed model and loopback/cloud disabled. No external provider, no real health records inspected; preserve config for QA restarts, fallback remains labeled.


- Iteration 29: weekly planned-slot indicators are not actual food consumption. New future assignments capped at +14 days by client/server; prior records remain readable. Explicit curated recipe categories, no guesses for linked recipes; photo allowlist and visible serving-illustration credits, no automatic network fetch. Existing meal preference schema and owner boundaries unchanged.


- Iteration 30: the basket is explicit independent user-owned state, not the derived weekly list or food diary. Use actual planned snapshot selected indices, deterministic source key and owner serialization, independent manual rows. Personal recipes are private authored source, never automatically matched without verified metadata. Ingredient-only constraints do not certify allergens/traces or religious standards. Telegram banner never guesses an unverified handle; no runtime external transfer without explicit user action.


- Iteration 32: recipe extraction sends only user-entered text to verified loopback Ollama, returns source-validated nonpersistent draft, cannot invent unconfirmed quantities or steps. Owner photo is a separate bounded metadata-free private JPEG keyed by owner+recipe; authenticated no-store and scope-checked UI, no shared cache. Plan snapshots retain ingredient/portions independent of photo revision. Direct user-provided Telegram URL opens only from explicit tap; integration permissions unchanged. Remove displayed duplicate profile entry, not actual preference records or ingredient checks.


- Iteration 33: notification small icon must be platform-tinted alpha shape; large icon optional. Widgets are local-date/owner/origin/session-scoped snapshots, no defaults when unknown, no personal brief on launcher, pending entries separate from confirmed totals. Quick action never consumes stale marker, external route stays pending until an authenticated app destination. Event-based account invalidation clears local widget and wearable snapshot; OS retains RemoteViews until next refresh. QA SMTP authentication verified; encrypted local credential and config preserved on restart, no secrets or outbound test mail in repository.

- Iteration 34: treat successful nullable meal payload as an empty diary through explicit Retrofit Response; never silence transport/parse errors or synthesize records. Reuse shared numeric editor without changing registration validation.
