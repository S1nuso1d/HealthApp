# HealthApp Stabilization, Profile and Community Implementation Plan

## H06/H07 continuation — 2026-12-20

- H06 current verification: `ScreenHeader` now uses canonical geometry/icon tokens and `AppScreen` applies the shared wide-window content limit; Android unit tests, debug APK, lint and E2E APK passed. H06 is `TECHNICALLY_VERIFIED` for the shared foundation, with manual visual acceptance user-owned.
- H07 current implementation: paginated Health Connect reads, availability/provider-update distinction, partial permission counts, bounded checkpoint/overlap import window, resting HR/HRV/hydration/body-temperature mappings and backend repeat-import deduplication are implemented.
- H07 limitation: current `ImportBatchRequest` has no stable Health Connect external record ID or deletion/change-set field. True change-token upsert/deletion synchronization remains `IN_PROGRESS` and is not claimed as verified; the current fallback is bounded and idempotent for repeated values.
- H07 automated verification: backend `190 collected / 188 passed / 2 skipped`; Android `testDebugUnitTest`, `assembleDebug`, `lintDebug`, `assembleE2e` passed.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stabilize the Android/backend baseline, simplify the profile information architecture, and evolve existing clubs into a safe, configurable community MVP without inventing unsupported device integrations.

**Architecture:** Keep the backend as a modular monolith and extend the existing social domain instead of creating a second community subsystem. Keep Android navigation and Compose design tokens centralized, separate external HTTP clients from the authenticated HealthApp client, and treat Mi Band BLE as an optional adapter behind a user-friendly official-data path. AI, food search, charts, and sleep auto-detection remain separate follow-up plans because they have independent data and platform risks.

**Tech Stack:** FastAPI, SQLAlchemy, Alembic, pytest, Kotlin, Jetpack Compose, Hilt, WorkManager, Retrofit/OkHttp, Health Connect, Android SDK/ADB.

**Spec:** Current HealthApp product request, `docs/SELF_AUDIT_RU.md`, `docs/INTEGRATION_V13_TESTS.md`, and `.cursor/rules/healthapp-compose-ui.mdc`.

## Global Constraints

- Preserve the existing uncommitted user changes; do not overwrite `.github/workflows/ci.yml`, `NetworkModule.kt.backup`, or `purge_users_keep_test.py`.
- Do not read, print, rotate, or change secrets, `.env` files, keystores, or user databases.
- Do not claim WorkManager, network, Mi Band, sleep auto-detection, or visual correctness without the corresponding runtime/device evidence.
- Do not add a dependency unless the existing stack cannot provide the required behavior and the dependency is justified separately.
- Keep medical explanations probabilistic and distinguish facts, observations, hypotheses, and recommendations.
- Keep existing API compatibility unless a migration and client compatibility path are included.

## Review Focus

- Worker creation and retry behavior: the same Hilt configuration must work in the merged manifest and installed APK; pin with an Android test and a device log check.
- External API routing: OpenFoodFacts/FatSecret requests must not receive the HealthApp base URL or user Bearer token; pin with interceptor tests.
- Community authorization: owner/admin/member transitions, private membership, comment locking, reaction allowlists, and moderation actions must be owner-scoped; pin with backend resource-isolation tests.
- Profile usability: rare actions must not compete with daily health actions; pin with Compose semantics checks, large-font checks, and screenshot review.
- Mi Band and sleep recording: unsupported automatic key extraction or sleep detection must result in an honest guided state, not a fake success; pin with capability-state tests.

---

### Task 1: Establish a reproducible Android/backend baseline

**Files:**
- Review before modification: `.github/workflows/ci.yml` (currently modified by the user)
- Create: `HealtApp-front/app/src/main/java/com/example/healtapp/di/ExternalHttpClient.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/di/NetworkModule.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/data/network/interceptor/DynamicBaseUrlInterceptor.kt`
- Create: `HealtApp-front/app/src/test/java/com/example/healtapp/data/network/DynamicBaseUrlInterceptorTest.kt`
- Create or modify: `HealtApp-front/app/src/test/java/com/example/healtapp/data/network/WorkerConfigurationTest.kt`
- Create: `HealthApp-back/backend/tests/test_external_client_isolation.py`

**Interfaces:**
- The authenticated HealthApp client continues to use `ApiServerConfig` and auth interceptors.
- External clients use an explicit fixed base URL and no auth interceptor.
- Worker creation remains provided by `HealthApp.workManagerConfiguration` and `HiltWorkerFactory`.

- [x] Inspect and reconcile the existing CI diff before touching it; retain compile, unit-test, lint, and release/R8 coverage unless there is a documented reason to change it.
- [x] Add failing interceptor tests proving that an external request keeps its own host and has no `Authorization` header.
- [x] Implement separate Retrofit/OkHttp wiring for external providers.
- [x] Add a test or test seam that verifies the Hilt Worker configuration is available without reflective `(Context, WorkerParameters)` construction.
- [x] Run backend targeted tests and Android `testDebugUnitTest`/`lintDebug` in a supported JDK environment.
- [x] Install the debug APK on the Xiaomi device, capture WorkManager logs, and verify HTTP responses after `adb reverse`.

**Acceptance:** No external provider receives the HealthApp token or base URL; the two reported Worker classes reach a terminal success/retry state without `NoSuchMethodException`; the four baseline endpoints return documented HTTP responses.

### Task 2: Rebuild the profile information architecture

**Files:**
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/profile/ui/ProfileScreen.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/profile/ui/components/ProfileSettingsCard.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/profile/ui/components/ProfileIntegrationsCard.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/profile/ui/components/ProfileNavLink.kt`
- Review/modify: `HealtApp-front/app/src/main/java/com/example/healtapp/core/navigation/AppNavGraph.kt`
- Review/modify: `HealtApp-front/app/src/main/java/com/example/healtapp/core/navigation/NavRoutes.kt`
- Create: `HealtApp-front/app/src/test/java/com/example/healtapp/features/profile/ProfileInformationArchitectureTest.kt`

**Interfaces:**
- Keep profile editing, goals, theme, privacy, integrations, community, and account actions available through navigation or secondary sheets.
- The profile landing screen exposes only identity, health summary, active integrations, and a small number of high-frequency actions.

- [ ] Define three visible groups: `Мой профиль`, `Здоровье и интеграции`, and `Настройки и данные`.
- [ ] Move rare actions (import/export, password, privacy, server, guides, logout) behind a single settings entry point.
- [ ] Keep Mi Band and Health Connect under one integrations destination instead of separate competing cards.
- [ ] Remove duplicate buttons and preserve deep links/back navigation.
- [ ] Add semantics labels and Compose checks for visible actions, disabled states, and large text.
- [ ] Review light/dark screenshots at compact and large widths before approving visual changes.

**Acceptance:** The profile landing screen has one clear primary action, no duplicate integration links, and all existing capabilities remain reachable within at most two taps from the appropriate group.

### Task 3: Community administration MVP on top of existing clubs

**Files:**
- Modify: `HealthApp-back/backend/app/models/social.py`
- Modify: `HealthApp-back/backend/app/api/social.py`
- Create: `HealthApp-back/backend/alembic/versions/0006_community_controls.py`
- Create: `HealthApp-back/backend/tests/test_community_admin.py`
- Create: `HealthApp-back/backend/alembic/versions/0007_community_lifecycle.py`
- Create: `HealthApp-back/backend/tests/test_community_access_control.py`
- Create: `HealthApp-back/backend/tests/test_community_moderation.py`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ui/ClubDetailScreen.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ui/ClubsScreen.kt`
- Modify: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ui/components/CreateClubSheet.kt`
- Create: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ClubSettingsPolicy.kt`
- Create: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ui/components/ClubControlsSection.kt`
- Create: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ui/ClubModerationScreen.kt`
- Create: `HealtApp-front/app/src/main/java/com/example/healtapp/features/social/ui/ClubManagementPanel.kt`

**Interfaces:**
- Extend the existing `Club`, `ClubMember`, and `ClubPost` domain; do not create a parallel `Community` domain in the first version.
- Add explicit settings for visibility/join policy, comments enabled, post permissions, and a validated reaction allowlist of 1–3 emoji.
- Preserve `creator_id` as owner compatibility and introduce explicit owner/admin/member authorization rules.

- [x] Add a migration for community settings and post controls using SQLite/PostgreSQL-compatible types.
- [x] Add owner/admin-only update endpoints for settings and member moderation.
- [x] Add per-post comment locking and reaction allowlist validation.
- [x] Add moderation actions for delete/hide post, remove comment, member ban/restriction, and audit event creation.
- [x] Add backend tests for unauthorized access, private communities, role transitions, reaction limits, comment locks, and idempotent moderation.
- [x] Add Android settings UI with a compact three-section form and preview of allowed reactions.
- [x] Add UI/API state carriers for member, moderator, owner, pending join, banned, and read-only community; full device lifecycle remains C05.

### Community 2.0 completion ledger

Latest C05 verification: confirmed H1–H5 security findings and related integrity risks are fixed and regression-tested. Backend result is `189 collected / 187 passed / 2 skipped`; targeted Community/account-deletion result is `24 passed`; compileall and isolated migration cycle passed. Android unit tests, debug APK, lint, external-network regression, Xiaomi HTTP baseline and WorkManager runtime checks passed. H04 is `TECHNICALLY_VERIFIED`; administrative UI is `USER_ACCEPTANCE_PENDING`. PostgreSQL runtime concurrency remains unconfirmed.

Latest H05 update: Profile 2.0 received a minimal acceptance-safe polish on top of the existing compact hub. The hero card now exposes an explicit edit action, initial loading is represented by the canonical `LoadingView`, and the duplicate Mi Band landing link was removed in favor of the existing Integration Center. Android `testDebugUnitTest`, `assembleDebug`, and `lintDebug` passed after the change; the Xiaomi screenshot review covered the main profile in dark theme at standard and `font_scale=1.3`, with the device font scale restored to `1.0`. H04/H05 remain open for the isolated owner/admin runtime lifecycle, light-theme review, and full nested-screen acceptance.

Continuation update: `.h04-e2e` isolated backend/API flow passed profile persistence and Community lifecycle through owner/admin/moderator/member/outsider fixtures; `13` audit events were produced. The reusable `e2e` Android build type (`com.healthapp.android.e2e`) is isolated from the production package. Profile bottom sheets use IME/navigation insets and the Profile landing screen has explicit bottom scroll padding; the existing main-hub visual checks passed. H05 is `TECHNICALLY_VERIFIED` for the implemented scope; nested UI and Integration Center device checks are `USER_ACCEPTANCE_PENDING` and are no longer run by Codex without a separate request.

- [x] C02: explicit owner/admin/moderator/member role hierarchy, private join requests, post policy and IDOR/cross-community regression coverage.
- [x] C03: restrictions with expiry/revoke, reports with deduplication/review, audit log, content deletion, owner transfer and account-deletion cleanup.
- [x] C04: SocialApi/DTO/repository/ViewModel integration and compact `ClubManagementPanel`; posting policy connected to existing settings/create flows.
- [x] Backend full pytest suite and isolated Alembic upgrade verified.
- [x] Android unit tests, debug APK and lint verified after C04.
- [x] C05 security review: independent read-only review completed; residual P2 risks are tracked below.
- [ ] C05 runtime/UI: user acceptance of the administrative lifecycle and visual scenarios.
- [ ] H05 Profile acceptance: user acceptance of nested save/reopen flows and Integration Center runtime.

Security review delta: the independent read-only review found eight findings. The two high-priority authorization/read-access findings and the private metadata/health-field exposure were addressed in the current slice. Remaining medium risks are explicitly tracked: active-restriction DB invariant, migration downgrade safety, ownership re-check during account deletion, and fully atomic poll storage.

**Acceptance:** A community owner can create a private/public community, assign admins, close comments, choose at most three reactions, restrict posting, and moderate members/posts. A non-admin cannot bypass any restriction through the API.

### Task 4: Split follow-up work into independent plans

The following areas must not be implemented in the same diff as community administration:

- **Mi Band 8+:** first verify official Health Connect/Mi Fitness data paths. Keep BLE as an advanced fallback; do not promise automatic `auth_key` extraction from another app's private storage. Create a guided onboarding state and store credentials only in encrypted storage if BLE remains supported.
- **AI meal plans and product search:** define a normalized food-source priority, barcode validation, source provenance, conflict resolution, and tests for incorrect/partial product data before improving prompts.
- **Charts:** introduce a common chart model with `bar`, `line`, and `area` display modes, accessible labels, empty/insufficient-data states, and persisted per-user preference. Do not duplicate chart logic per feature.
- **Sleep audio:** separate manual recording from automatic sleep detection. Automatic start requires a defensible signal from a device/Health Connect; microphone silence alone is not proof that the user fell asleep. Add privacy consent, battery limits, foreground-service behavior, and explicit recording indicators.
- **Fasting:** redesign the existing `FastingTabContent` around one status card, one primary action, one plan selector, and contextual history; validate medical copy and accessibility.

Each follow-up area gets its own plan and regression suite after Task 1 establishes a buildable baseline.

## Definition of Done for the first implementation tranche

- [ ] Task 1 passes targeted tests and has device evidence.
- [ ] Profile redesign has reviewed light/dark screenshots and semantics checks.

## Development strategy update

- Manual Android acceptance is owned by the user unless explicitly requested otherwise; Codex records it as `USER_ACCEPTANCE_PENDING`.
- H04 is `TECHNICALLY_VERIFIED` with PostgreSQL runtime concurrency still unconfirmed.
- H05 implementation is treated as `TECHNICALLY_VERIFIED` for the existing scope after automated Android checks; manual acceptance remains separate.
- H06 starts on the existing Compose design system and shared tokens. No parallel component library is permitted.
- H06 first tranche: shared button, tabs, message and empty/error state components were aligned to `Dimens`; `testDebugUnitTest`, `assembleDebug`, `lintDebug`, `assembleE2e` and `git diff --check` passed.
- [ ] Community migration applies twice and community authorization tests pass.
- [ ] No user-owned dirty file was overwritten.
- [ ] Git diff and changed-file scope are reviewed.
- [ ] Remaining Mi Band, AI, chart, and sleep limitations are documented rather than hidden.
