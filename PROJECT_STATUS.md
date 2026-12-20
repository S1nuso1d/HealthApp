# HealthApp — текущий статус

## H06/H07 current technical update — 2026-12-20

- H06 Design System 2.0: `TECHNICALLY_VERIFIED` for the shared Compose foundation and source-level screen integration. Canonical tokens now cover shared controls, state surfaces, header geometry, icon sizes and wide-window content limits. Manual visual acceptance remains `USER_ACCEPTANCE_PENDING`.
- H07 Health Connect: `IN_PROGRESS`. Availability/provider-update handling, partial permission accounting, bounded incremental fallback window, paginated record reads, four additional supported record mappings and repeat-import deduplication are implemented and automatically verified.
- Health Connect currently imports: steps aggregate, sleep sessions (stage details are not yet normalized into the backend sleep DTO), exercise sessions, heart rate, resting heart rate, HRV RMSSD, blood pressure, oxygen saturation, blood glucose, weight, height, body fat, basal metabolic rate, VO2 max, power, speed, distance, active/total calories, nutrition, hydration and body temperature.
- The current import API does not carry Health Connect `metadata.id`/client record IDs and has no deletion/change-set contract. Therefore true change-token upsert/deletion synchronization and concurrent database uniqueness are not claimed as complete; the client uses a bounded timestamp overlap and the backend deduplicates Health Connect imports by owner/source/time/metric values.
- PostgreSQL runtime verification remains unconfirmed. No device/manual UI acceptance was run in this iteration by design.

## H06/H07 automated verification

- Backend: `pytest -ra -p no:cacheprovider` — `188 passed, 2 skipped, 4 warnings in 36.93s`; `190 collected`. Added `test_health_connect_import_idempotency.py`.
- Android: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleE2e --no-daemon --max-workers=1` — `BUILD SUCCESSFUL`.
- `git diff --check` remains required before handoff; no user CI, secrets or databases were changed.

Дата обновления: 2026-12-20  
Ветка: `v14`  
Рабочая копия: `C:\Project\HealthApp`

## Текущее состояние

Проект развивается как Android-приложение на Kotlin/Compose с FastAPI backend. Backend использует SQLAlchemy/Alembic и SQLite в локальном окружении; production-сценарий должен оставаться совместимым с PostgreSQL. Основной приоритет текущей итерации — восстановить воспроизводимый baseline перед дальнейшими UI и продуктовыми изменениями.

## Выполнено

- Разделён внутренний HTTP-клиент HealthApp и внешний клиент OpenFoodFacts; внешний клиент не использует `DynamicBaseUrlInterceptor` и `AuthInterceptor`.
- Добавлен regression-тест изоляции внешнего клиента; Kotlin test source компилируется.
- В community backend добавлены public/private visibility, настройки комментариев, allowlist из 1–3 реакций, комментарии и реакции постов.
- Добавлена миграция `0006_community_controls` и lightweight schema patch для локального dev-окружения.
- Для community API добавлены тесты прав, private-доступа, comment lock и ограничения реакций.
- Миграция проверена на временной SQLite-БД при первом и повторном `alembic upgrade head`.
- Найден и подтверждён локальный JDK 21: `C:\jdk-21`; Gradle Wrapper 8.13 успешно запускается с ним.
- Для устранения `ClassNotFoundException: worker.org.gradle.process.internal.worker.GradleWorkerMain` использован локальный junction `C:\Project\HealthApp\.gradle` на существующий Gradle cache: Unicode-путь пользовательского cache ломал classpath worker-процесса в текущем окружении.
- Исправлены подтверждённые Android lint/runtime-safety проблемы: permission guards для уведомлений, location и microphone, API 26-совместимый обход дат, Android 13 BLE status code, Compose interaction state и camera opt-in.
- Исправлен формат локального `HealtApp-front/local.properties` для пути Android SDK; остальные параметры не менялись.
- Добавлен `androidx.hilt:hilt-compiler:1.2.0` через KSP; Hilt начал генерировать `HealthConnectSyncWorker_AssistedFactory` и `OfflineSyncWorker_AssistedFactory`, а карта WorkerFactory перестала быть пустой.
- Каталожные тесты приведены к фактическому multipart-контракту `POST /meal/foods/catalog`; дополнительно изолирован rate-limit тест AI от внешней LLM и синхронизирована input-boundary фикстура с обязательным `meal_time`.

## Незавершённое и блокеры

- `pytest` с FastAPI/Starlette `TestClient` зависает даже на минимальном FastAPI-приложении внутри sandbox: блокировка происходит при создании Windows asyncio socketpair. Вне sandbox targeted tests выполняются.
- ADB 36.0.0 работает; Xiaomi подключён как `device`, debug APK установлен без удаления данных, reverse для 8001 активен.
- WorkManager runtime подтверждён на Xiaomi: `HealthConnectSyncWorker` и `OfflineSyncWorker` завершились `Worker result SUCCESS`; прежний `NoSuchMethodException` для Worker-конструкторов не воспроизвёлся.
- Полный backend suite проходит: 170 passed, 2 skipped; остаются только предупреждения Starlette/AnyIO.
- H04 Community 2.0: backend lifecycle, moderation UI foundation и security hardening реализованы; acceptance остаётся открытым из-за отсутствия изолированного owner/admin E2E на Xiaomi.
- H05 Profile 2.0: компактный hub уже существует и точечно улучшен; полная acceptance остаётся открытой до проверки light theme и вложенных profile-сценариев при крупном шрифте.
- Графики, Mi Band onboarding, AI-питание, barcode quality и sleep auto-detection не входят в текущий пакет и не считаются реализованными этой итерацией.

## Проверки текущего baseline

- `C:\jdk-21\bin\java.exe -version`: JDK 21.0.12.1.
- `gradlew.bat --version` с локальным `GRADLE_USER_HOME=C:\Project\HealthApp\.gradle`: Gradle 8.13, daemon JVM JDK 21.
- `:app:testDebugUnitTest --no-daemon --max-workers=1`: `BUILD SUCCESSFUL`.
- `:app:assembleDebug --no-daemon --max-workers=1`: `BUILD SUCCESSFUL`.
- `:app:lintDebug --rerun-tasks --no-daemon --max-workers=1`: `BUILD SUCCESSFUL`; 198 предупреждений и 4 подсказки, ошибок нет.
- `:app:testDebugUnitTest --tests com.example.healtapp.di.ExternalNetworkModuleTest --no-daemon --max-workers=1`: `BUILD SUCCESSFUL`.
- Generated Hilt component содержит четыре WorkerFactory registration, включая `HealthConnectSyncWorker` и `OfflineSyncWorker`.
- Merged manifest не содержит активного `androidx.work.WorkManagerInitializer`; инициализация остаётся через `HealthApp.workManagerConfiguration`.
- `tests/test_community_admin.py -q`: `4 passed` вне sandbox.
- `tests/test_catalog_integrity.py tests/test_barcode_resolution.py tests/test_barcode_and_labels.py tests/test_delete_account.py -q`: `20 passed`.
- `pytest -q` вне sandbox: `170 passed, 2 skipped`.
- На Xiaomi: `adb install -r` завершился `Success`; `adb reverse --list` показывает `UsbFfs tcp:8001 tcp:8001`.
- На Xiaomi фактически получены `200 OK`: `/profile/me`, `/auth/refresh`, `/hydration/today`, `/activity/history`.
- На Xiaomi приложение запустилось; WorkManager Health Connect и offline workers дали `SUCCESS`.
- Python `compileall` для изменённых backend-файлов: пройдено ранее для community slice.
- `alembic upgrade head` на временной SQLite-БД, затем повторный `upgrade head`: пройдено.
- `pytest --collect-only`: тесты собираются; runtime pytest block остаётся открытым.
- `git diff --check`: пройдено; предупреждение LF/CRLF не является ошибкой.

## H04/H05 acceptance update

- Android Profile 2.0 точечно улучшен без создания параллельной архитектуры: добавлено явное действие редактирования в персональную карточку, добавлено начальное loading-состояние, дублирующий пункт Mi Band убран с landing screen; подключённый Integration Center сохранён единственной точкой входа для интеграций.
- `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug --no-daemon --max-workers=1`: `BUILD SUCCESSFUL` после исправлений профиля. `git diff --check` пройден.
- На Xiaomi `89e5be56` свежий APK установлен через `adb install -r` без очистки данных. Профиль визуально проверен в dark theme при стандартном и увеличенном системном шрифте; проверены hero-card, edit action, tabs, цели, прокрутка и нижняя навигация. Наложений и обрезания в доступной области не обнаружено; горизонтальные tabs остаются scrollable на крупном шрифте.
- Системный `font_scale` восстановлен с `1.3` на `1.0`. Изменения темы и пользовательские данные не затрагивались.
- H04 не закрыт: административный lifecycle через два изолированных аккаунта на Xiaomi не выполнялся, поскольку текущий аккаунт не является owner/admin; не изменялись реальные сообщества и роли.
- H05 не закрыт полностью: текущая runtime-проверка подтверждает основной профиль и крупный шрифт в dark theme, но light theme, вложенные экраны сохранения и полный сценарий Integration Center не приняты как проверенные в этой итерации.

## H04/H05 continuation update

- Подготовлен изолированный E2E-контур `.h04-e2e`: временная SQLite-база, backend на `18001`, пять тестовых аккаунтов (`owner`, `admin`, `moderator`, `member`, `outsider`) и disposable community. API-сценарий успешно выполнил profile `PUT → GET` persistence, private join flow, роли, post/comment/reaction, mute/unmute, report/review, owner transfer и audit log (`13` audit events). Временный backend остановлен после проверки.
- Добавлен локальный `e2e` build type с package `com.healthapp.android.e2e`; `:app:assembleE2e` прошёл. Установка на Xiaomi была отклонена системой с `INSTALL_FAILED_USER_RESTRICTED`, поэтому Android UI lifecycle H04 пока не подтверждён. Для продолжения нужен один физический шаг: разрешить установку через USB/подтвердить системный диалог на Xiaomi, затем установить `app-e2e.apk` и повторить сценарий.
- Profile 2.0 дополнительно усилен: `ProfileFormSheet` и `ProfileGoalsEditSheet` учитывают IME/navigation insets, а `ProfileScreen` оставляет нижний scroll padding под overlay navigation. Последняя карточка проверена на Xiaomi после прокрутки до конца и полностью доступна.
- Light theme проверена фактическим screenshot основного Profile; dark theme восстановлена. Стандартный и увеличенный шрифт проверены для основного Profile hub. Вложенное UI-сохранение профиля остаётся неподтверждённым до установки отдельного E2E package; backend persistence подтверждён.

## Следующий этап

1. Провести независимое ревью текущего diff и зафиксировать ограничения baseline.
2. Реализовать Android community settings/moderation UI с серверными проверками уже существующего backend slice.
3. Перейти к компактному Profile hub после согласования визуального направления.

## Риски

- Runtime подтверждён на одном Xiaomi/debug-сценарии; это не заменяет проверку других Android API/производителей.
- Локальный dev schema patch не заменяет проверку production PostgreSQL.
- BLE Mi Band с ручным auth key остаётся ограниченным и не должен позиционироваться как бесшовная интеграция для обычного пользователя.
- Автоматическое начало записи сна нельзя считать определением сна без надёжного сигнала устройства и явного privacy flow.
## Latest iteration: community controls

- Android community DTOs now carry `visibility`, `comments_enabled`, and `allowed_reactions` for create, read, and update flows.
- The existing admin settings tab now exposes public/private visibility, a comment switch, and a validated allowlist of one to three reactions.
- The create-community sheet exposes the same controls, so the first owner configuration is not lost after creation.
- Local `ClubSettingsPolicy` guardrails and unit tests prevent invalid visibility, duplicate reactions, removal of the last reaction, and selection of a fourth reaction. Backend validation remains authoritative.
- Device check: the debug APK was installed over the existing app on Xiaomi without clearing data; the create-community screen and controls were visually inspected from screenshots. No community was created during the check.

Current limitation: member role/removal UI exists, but ban, mute, report, moderation audit log, join requests, and complete owner-transfer lifecycle are still follow-up work. The existing member fixture was not an admin, so the admin-only edit tab was not runtime-submitted on device; compilation and the create flow were verified.

## Community 2.0 — итерация завершения C02/C03/C04

- Backend реализует роли `owner`, `admin`, `moderator`, `member` с отдельным `owner_id`; `creator_id` сохранён как исторический источник совместимости.
- Добавлены join requests, post policy `all_members`/`admins_moderators`, ban/mute с причиной и сроком, жалобы, moderation audit log, передача владения и серверное удаление публикаций/комментариев.
- Добавлена миграция `0007_community_lifecycle`; `alembic upgrade head` успешно выполнен на отдельной временной SQLite-БД. Удаление аккаунта учитывает lifecycle-таблицы и переданные сообщества.
- Backend targeted community suite: `12 passed`; полный suite завершён без падений, `2 skipped`.
- Android получил DTO/API/repository/ViewModel для lifecycle и компактный `ClubManagementPanel` с участниками, поиском, заявками, жалобами, ограничениями, audit log и подтверждением передачи владения. Канонический блок настроек теперь сохраняет post policy.
- Android проверки: `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug` — `BUILD SUCCESSFUL`.
- Xiaomi `89e5be56`: APK установлен через `adb install -r`, данные не очищались, `adb reverse tcp:8001 tcp:8001` активен; приложение запускается, baseline endpoints возвращают `200 OK`. Административный runtime lifecycle пока не подтверждён: текущий пользователь не является администратором существующего клуба, отдельное QA-сообщество через UI не создано.

### Неподтверждено

- Независимое read-only security review выполнено отдельным агентом; остаточные P2-риски перечислены ниже.
- Полный административный сценарий на Xiaomi с двумя тестовыми аккаунтами требует изолированных owner/admin credentials.
- Визуальный аудит Management UI на светлой/тёмной теме и при крупном системном шрифте ещё не проведён.
## Security review completion

## C05 final verification update

- Исправлены подтверждённые риски H1–H5: автоматическое повышение роли при уходе администратора, потеря moderation history при удалении аккаунта, обход ban через shared-club access, невалидный `creator_id` после передачи владения и PostgreSQL-несовместимое boolean-выражение в миграции.
- Усилены связанные инварианты: уникальность активного restriction, единый normalized source для poll votes, повторная проверка ownership под блокировкой, запрет передачи владения muted/ban-пользователю, отзыв restriction после удаления участника и защита moderator от удаления контента владельца.
- Backend: `189 tests collected`, `187 passed`, `2 skipped`; целевой Community/account-deletion набор — `24 passed`; `compileall` — passed; изолированный Alembic `upgrade → downgrade → upgrade` — passed.
- Android: `testDebugUnitTest`, `assembleDebug`, `lintDebug` — `BUILD SUCCESSFUL`; `ExternalNetworkModuleTest` запущен отдельно; generated Hilt map содержит `HealthConnectSyncWorker` и `OfflineSyncWorker` factories.
- Xiaomi `89e5be56`: debug APK установлен без очистки данных, `adb reverse tcp:8001 tcp:8001` активен; `/profile/me`, `/auth/refresh`, `/hydration/today`, `/activity/history` получили `200 OK`; оба Worker завершились `SUCCESS`.
- H04 пока не закрыт: полный двухаккаунтный административный UI-сценарий не выполнен на устройстве. Текущий runtime evidence подтверждает baseline и обычный community UI, но не заменяет изолированный owner/admin E2E.

- Independent read-only security review completed by a dedicated reviewer. It covered role boundaries, IDOR/cross-community isolation, ban/read access, and community privacy exposure.
- The remaining items are P2 engineering risks: active-restriction DB invariant, migration downgrade safety, ownership re-check during account deletion, and fully atomic poll storage.

## Security review delta

- Независимое read-only review завершено: проверены границы ролей, IDOR/cross-community isolation, ban/read access и приватность community-контекста.

- Закрыто: owner-role escalation через PATCH schema, чтение community API после active ban, раскрытие private-club metadata для outsider, health-поля в community user cards и неограниченные community text/poll inputs.
- Усилено: `with_for_update()` для restriction lookup и poll vote lookup на PostgreSQL; SQLite остаётся single-process dev baseline без полноценной row-lock семантики.
- Осталось P2: атомарный DB-инвариант для active restrictions, безопасный downgrade частично подготовленной migration, ownership re-check в account deletion и полноценная concurrent poll storage. Эти пункты не выдаются за завершённые.

## Next priority

1. Разрешить установку `com.healthapp.android.e2e` на Xiaomi и завершить административный UI lifecycle H04.
2. Выполнить nested save/reopen и Integration Center runtime для H05 Profile 2.0.
3. После закрытия H04/H05 перейти к отдельному H06 Design System 2.0.

## Strategy update — technical readiness vs user acceptance

- H04 Community 2.0: `TECHNICALLY_VERIFIED`. Backend baseline (`189 collected, 187 passed, 2 skipped`), isolated API E2E, security fixes and migration checks are recorded. Administrative UI lifecycle is `USER_ACCEPTANCE_PENDING` and is no longer run by Codex without a separate request. PostgreSQL runtime concurrency verification remains unconfirmed.
- H05 Profile 2.0: `TECHNICALLY_VERIFIED` for the implemented scope after source-level linkage review and the existing Android build/test baseline. The hub exposes real routes for personal data, health, community, settings/privacy, import/export, integrations and account actions; no fictitious actions were added. Manual device acceptance remains `USER_ACCEPTANCE_PENDING`.
- H06 Design System 2.0: `IN_PROGRESS`. Existing tokens and shared Compose primitives are being consolidated; no parallel component system is introduced.
- Manual device scenarios are now listed for the user rather than executed by Codex. Absence of manual acceptance does not block H06 unless automated checks reveal a critical defect, security issue or data-integrity problem.
- H06 shared-layer tranche: `AppButton`, `RoundedSectionTabs`, `AppMessageBanner`, `EmptyStateView` and `ErrorStateView` now consume the canonical `Dimens` spacing/radius/border tokens instead of local duplicates. `DESIGN.md` records the component, token, state, accessibility and theme contract.
- Automated verification after the H06 tranche: `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug` and `:app:assembleE2e` all completed with `BUILD SUCCESSFUL`; `git diff --check` passed. No device UI acceptance was run under the updated strategy.
- H06 shared-layer tranche: `AppButton`, `RoundedSectionTabs`, `AppMessageBanner`, `EmptyStateView` and `ErrorStateView` now consume the canonical `Dimens` spacing/radius/border tokens instead of local duplicates. `DESIGN.md` records the component, token, state, accessibility and theme contract.
- Automated verification after the H06 tranche: `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug` and `:app:assembleE2e` all completed with `BUILD SUCCESSFUL`; `git diff --check` passed. No device UI acceptance was run under the updated strategy.

## Strategy update — technical readiness vs user acceptance

- H04 Community 2.0: `TECHNICALLY_VERIFIED`. Backend baseline (`189 collected, 187 passed, 2 skipped`), isolated API E2E, security fixes and migration checks are recorded. Administrative UI lifecycle is `USER_ACCEPTANCE_PENDING` and is no longer run by Codex without a separate request. PostgreSQL runtime concurrency verification remains unconfirmed.
- H05 Profile 2.0: `TECHNICALLY_VERIFIED` for the implemented scope after source-level linkage review and the existing Android build/test baseline. The hub exposes real routes for personal data, health, community, settings/privacy, import/export, integrations and account actions; no fictitious actions were added. Manual device acceptance remains `USER_ACCEPTANCE_PENDING`.
- H06 Design System 2.0: `IN_PROGRESS`. Existing tokens and shared Compose primitives are being consolidated; no parallel component system is introduced.
- Manual device scenarios are now listed for the user rather than executed by Codex. Absence of manual acceptance does not block H06 unless automated checks reveal a critical defect, security issue or data-integrity problem.
