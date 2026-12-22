# Architecture V5

Android → HealthApp FastAPI → storage; preserve existing Compose architecture and user-defined design. Backend owns normalized catalog and health record contracts; third-party APIs should be server-side unless existing verified adapter requires otherwise.

- Network: local debug USB/emulator uses loopback; opt-in LAN selects a trusted local private IPv4 address. Production remains HTTPS. A selected server is a security boundary: tokens, requests, caches and queued writes must not silently cross it.
- Health Connect: aggregate genuine per-day measurements, distinguish denied/missing/zero and source/device, no synthetic workouts. Keep existing API compatibility until a verified migration permits stable external IDs and change/delete sync.
- Catalog: use existing service and provider clients; preserve attribution, original basis and nullable nutrients, do not persist a provider's records unless its license allows it.
- Wearables: source-provided Health Connect records first; do not infer a hardware model from writer-app package. Gadgetbridge can serve as separate optional writer; direct BLE experimental until tested.
- Receptoria: the previously agreed M04 read-only integration remains separate from V5, no medical-data exchange with Telegram by default.

## V5.1 refinements
- HC raw records: SDK type and UUID + data origin + last modification mapped to the existing versioned import contract. The backend scopes writes to authenticated owner and source, canonicalizes UTC and keeps a stable identity; per-record savepoints reject collisions without destroying manual/legacy rows. Daily StepsDaily retains explicit local date and measured zero, not reconstructed workouts. Raw distance/energy samples are not attributed to every overlapping workout.
- Manual snapshot reads up to 30 permitted days; absence is not deletion. No background/automatic ingestion until a durable owner/origin/device-scoped cursor and permission-loss strategy exist. Backend accepts explicit deletion tombstones only.
- Migration guard uses SQLite backup API, integrity/FK preflight and disposable rehearsal, no direct mutation of active working DB. Owner lock shared across sleep writes; verified SQLite tests and one concurrent PostgreSQL transaction scenario, not full production certification.
- Android catalog clients consume stable bounded pages; local typing never automatically fans out to external providers; explicit search retries the same failed page, and selected meal numeric snapshot is independent of later catalog data.
- UI QA is opt-in debug-only separate application ID, forced local backend, no real data by default; route audit intent works only after actual authenticated login. Route launches test render, not the normal navigation sequence or full acceptance.

## V5.1 — approved product UI B
No new framework, server API or schema. Android UI reuses existing Compose ScreenHeader/AppCard, existing NavRoutes, and existing viewmodels/repositories. The export request/share action now belongs to DataPrivacyViewModel so import and export remain together without duplicated settings rows. Meal editor submits via existing MealViewModel.updateMealRecord and closes on successful callback; decimal format helpers are shared with draft conversion. Seasonal rank definitions remain on backend in achievement_service and are projected to UI by the existing gamification DTO; historic points stay untouched. Community friend/club transitions use existing routes. No dashboard code changed.

## V5.1 — стабильность API и границы UI

Workout POST/PUT reject reversed or incompatible mixed-timezone intervals before writing. Activity create allocates its idempotency UUID before the first HTTP request, passes the same key into the existing offline queue/replay, and retains exact request body/path; this protects lost responses after receipt storage but not the existing transaction gap before receipt storage. Note edits preserve avg_power_w. Server step-calendar explicit missing/zero overrides stale legacy activity; nullable old DTO fallback remains intentional. Profile forms send only section-owned fields; omitted goal/activity/manual KБЖУ and unchanged biometrics do not trigger unrelated server recalculation. Terminology “Каналы” is presentation-only; API /social/clubs, schema, IDs and roles unchanged. File transfer UI hidden; backend API, account policy and HC imports preserved.

## V5.1 — third QA slice
Weekly deterministic analytics and story are independent of optional AI brief response. Local typing stays local; explicit remote search may make at most two quota-guarded regional OFF calls and preserves genuinely returned rows. Historical nutrition operations reuse existing edit/delete handlers from calendar. BLE discovery is an explicit, bounded local diagnostic separated from authenticated connections and server sync; advertised name is not proof of device identity.

## V5.1 — expanded QA slice
Meal create writes new record and scoped IdempotencyKey receipt in one transaction. A concurrent unique conflict rolls back both, replays only the prior scoped receipt. Android retains the initial operation UUID, complete DTO and owner+origin scope for explicit safe replay; rejected HTTP operations do not enter the offline queue. Existing legacy queues are read compatibly; ambiguous IO results are not promised saved. Validation error envelope emits only loc/msg/type, not raw input or arbitrary exception context. Deleting a verified owned post explicitly deletes its own dependents in the same transaction (works even in SQLite FK-off test profile); no repair/migration of historical rows. HTTP QA script forces disposable DB and disables external keys, counts route/status only.

## Iteration 5 decisions reflected in implementation
Recommendation evidence is a typed allowlist from owner-scoped real insight window, not arbitrary provider text. Optional wording endpoint receives consent and an echoed exact evidence snapshot; backend revalidates current owner/active/data, transmits only metric/value/unit/window to configured provider, accepts A or B and applies fixed deterministic wording; all other responses use local wording.
M04 link truth is Receptoria-side sidecar. HealthApp only stores random immutable opaque ref in existing encrypted IntegrationCredential with owner serialization (not numeric account ID derivation), sends service-scoped bearer + ref, no user health profile or diary. Account deletion attempts revoke when reachable and removes local ref; Telegram owner has independent revoke. Authenticated read verifies current version; confirmed diary import uses atomic MealCreate receipt and requires complete known nutrition. Real production integration and assetlinks publication are separate.

## Iteration 22 — shared UI entry points
The current account's social projection opens a private route using existing ProfileEditViewModel / ProfilePersonalDataFields; the existing profile API and refresh bus remain the source of truth. Nutrition day summary shares its present/historical visual component while keeping the selected date and confirmed coverage separate from current goal references.

## Meal planning ownership (Iteration 27)

Owner-scoped `meal_preferences` and `meal_plan_entries` are HealthApp snapshots separate from MealRecord and legacy profile options. `/meal-planning` offers a local curated catalog and manual week assignments with versioned local/voluntarily linked recipes, immutable ingredient snapshots and derived grocery list. Receptoria remains authoritative for link status and recipe catalog; the health API transmits only pseudonymous link reference. No direct database access or implied external nutrition calculation. Migrations 0012 → 0013 additive.


- Iteration 29: additive `Recipe` metadata (`description`, `meal_categories`, `image_key`); `/meal-planning/recipes?category=` filters only explicit enum tags. Same weekly plan owner and persistent snapshots, 14-day upper bound for new slots, no migrations; image keys map to three local Android resources, external cookbook category unknown. Planner direct entry and preference re-entry use existing navigation and isolated state; re-fetch catalog, never write diary.


- Iteration 30 additive `personal_recipes` (owner + opaque recipe_id immutable snapshot) and `shopping_basket_items` (owner, line, optional source hash), 0014/0015; owner isolation and cascade erasure. POST `/meal-planning/recipes`, GET existing catalog, existing schedule source personal, `/meal-planning/basket` GET/from-plan/items/PUT/DELETE. Actual snapshot ingredient selection and dedup, existing week grocery API unchanged. Android independent basket VM, private recipe form and phase/step cooking view; no diary writes, external calls or background timer services.


- Iteration 32: authenticated local-only `/meal-planning/recipes/parse` uses bounded source text and validated draft, zero persistence until user-confirmed POST. `personal_recipe_photos`, migration 0016, composite FK owner+recipe and cascade, bounded metadata-free JPEG, authenticated POST/GET `/meal-planning/recipes/{id}/photo`, private photo revision projected to list/week. Client uses scoped streaming loader and system photo picker. No raw image or health records passed to model or external endpoint.


- Iteration 33: six Glance providers share `WidgetSnapshotStore` captured scope, observed flags, date/timestamp, local queue-derived pending hydration. `refreshAllWidgets` uses all providers; app session flow refreshes/clears wearable snapshot. Widget hydration delegates to durable pending sync, WorkManager reconciles confirmed summary. MainActivity retains allowed external route in state flow; AppNavGraph defers until active session/non-auth route. No new dependency or backend endpoint.

- Iteration 34: meal/today returns optional record; Android explicitly distinguishes successful null from network, HTTP and decoding failures via Response<MealDto>. Dashboard partial failure indicator remains intact.
