# HealthApp — дорожная карта

## Current H06/H07 status

- H06 Design System 2.0 — `TECHNICALLY_VERIFIED` for the shared foundation: canonical tokens, state surfaces, header/content geometry, accessibility-oriented touch targets and existing screen integration. Manual visual acceptance remains user-owned.
- H07 Health Connect — `IN_PROGRESS`: availability, partial permissions, paginated reads, bounded incremental fallback, supported mappings and idempotent repeat imports are implemented. The remaining architectural slice is a versioned backend contract for stable external record IDs, updates and deletions before enabling true change-token sync.
- H08 Offline First remains the next product stage after H07's external-record contract is designed; it is not implemented by the current fallback window.

Приоритеты упорядочены по риску и зависимости. Текущий этап не считается завершённым только по факту компиляции.

## P0 — Engineering baseline

- [ ] Исправить/объяснить зависание FastAPI TestClient на Windows.
- [ ] Запустить backend targeted и полный test suite с различением pass/fail/blocked.
- [ ] Подтвердить Gradle 8.13 + AGP 8.13.2 + JDK 21.
- [ ] Выполнить Android unit tests, debug build и lint.
- [ ] Восстановить ADB daemon или подготовить воспроизводимую ручную команду для обычного PowerShell.
- [ ] Проверить HTTP responses `/profile/me`, `/auth/refresh`, `/hydration/today`, `/activity/history` через Xiaomi.
- [ ] Проверить WorkManager creation, retry и фактический запуск workers в APK.

## P1 — Community product

- [x] Подтвердить текущий community backend regression suite и security hardening.
- [x] Ввести явные owner/admin/moderator/member правила, заявки, ban/mute/report и moderation audit log.
- [x] Завершить базовый `ClubSettingsScreen`/management panel и подключить lifecycle API к Android.
- [x] Добавить серверные проверки delete/hide post, remove comment, member restrictions и transfer ownership.
- [ ] Провести изолированный двухаккаунтный Xiaomi acceptance-сценарий без изменения реальных сообществ.

## P1 — Profile and navigation

- [x] Пересобрать Profile как компактный hub с четырьмя логическими вкладками: «Профиль», «Здоровье», «Сообщество», «Ещё».
- [x] Убрать дублирующий пункт Mi Band с landing screen; интеграции доступны через единый Integration Center.
- [x] Добавить явное редактирование персональной карточки и корректное initial loading-состояние.
- [ ] Проверить Compose semantics, large font, light/dark theme, loading/error/offline states.
- [ ] Завершить visual acceptance вложенных profile-экранов, light theme и сохранения после перезапуска.

## P2 — UI/UX system

- [ ] Зафиксировать дизайн-токены и канонические Compose components.
- [ ] Унифицировать графики с режимами bar/line/area, легендами и accessibility labels.
- [ ] Убрать дублирование Nutrition/Water/Fasting navigation.
- [ ] Провести визуальную проверку на компактной и крупной ширине до объявления UI-задач завершёнными.

## P2 — Health integrations and data quality

- [ ] Health Connect sync with explicit permissions, provenance and retry behavior.
- [ ] Mi Band 8+ onboarding через официальный доступный data path; BLE fallback не скрывает ограничений auth key.
- [ ] Нормализовать barcode search, источники, confidence и разрешение конфликтов продуктов.
- [ ] Повысить качество AI meal plans с учётом аллергий, consent, provenance и медицинских ограничений.

## P3 — Sleep and intelligence

- [ ] Разделить ручную запись сна и автоматическое определение сна.
- [ ] Не считать микрофонный RMS доказательством засыпания; использовать только подтверждённый device signal.
- [ ] Развивать Health Score, trends, correlations, habits и explainable recommendations после стабилизации данных.

## P3 — Release readiness

- [ ] Security/privacy audit, data deletion/export и log redaction.
- [ ] PostgreSQL production profile, Docker/CI, migrations, backup и monitoring.
- [ ] Release build, regression/E2E, privacy policy и support readiness.

## Актуальное состояние Community 2.0

- C05 backend/security считается технически подтверждённым текущими regression-проверками, но H04 acceptance остаётся открытым до изолированного owner/admin runtime-сценария на Xiaomi.
- H05 Profile 2.0 имеет рабочую compact-hub основу, IME/insets correction и прошёл сборку/unit/lint, dark/light screenshot review и large-font review основного hub; полная продуктовая приёмка ещё не заявляется до nested save/reopen и Integration Center runtime.
- Изолированный API E2E для H04/H05 прошёл на временной SQLite-базе. Android E2E package собран, но установка заблокирована Xiaomi `INSTALL_FAILED_USER_RESTRICTED`.

## H09 — Nutrition 2.0 × Receptoria

- Receptoria remains an independent product with a separate repository, backend, Telegram Bot and Telegram Mini App.
- Future linking is voluntary, consent-based and protected by a scoped API; no integration is implemented in this iteration.
- Receptoria owns culinary/product data; HealthApp owns the nutrition diary, health diary and health-derived analytics.

- Security review hardening and backend integrity checks are complete. C05 remains open only for isolated two-account Xiaomi lifecycle and visual review under light/dark/large font.

- [x] C02: роли, owner transfer boundary, заявки на вступление, policy публикаций и серверная иерархия полномочий.
- [x] C03: ban/mute/expiry, жалобы, audit log, удаление контента и account-deletion cleanup.
- [x] C04 foundation: Android DTO/API/repository/ViewModel и Management panel на канонических Compose-компонентах.
- [x] C05 security review and hardening: независимое read-only review выполнено; подтверждённые H1–H5 исправлены и покрыты regression-проверками.
- [x] C05 backend verification: `189 collected / 187 passed / 2 skipped`, Community/account-deletion `24 passed`, migration cycle и compileall пройдены.
- [ ] C05 runtime/UI: изолированный Xiaomi lifecycle с двумя тестовыми аккаунтами и visual acceptance light theme; dark theme и large font проверены для основного Profile hub.
- [ ] H05 Profile acceptance: nested save/reopen flows и Integration Center runtime; light/dark main hub и large font проверены.
- [ ] После C05/H05: отдельный H06 Design System 2.0, затем самостоятельные пакеты графиков, продуктов/штрихкодов, AI-питания, Mi Band onboarding и sleep detection.

## Status strategy update

- H04 Community 2.0 — `TECHNICALLY_VERIFIED`; Android administrative UI is `USER_ACCEPTANCE_PENDING`. PostgreSQL runtime concurrency remains unconfirmed.
- H05 Profile 2.0 — `TECHNICALLY_VERIFIED` for implementation and automated checks; manual device acceptance is `USER_ACCEPTANCE_PENDING`.
- H06 Design System 2.0 — `IN_PROGRESS`: consolidate existing Compose tokens/components, state surfaces, themes, accessibility and motion without introducing a parallel system.
- H06 is not blocked by pending manual acceptance. It is blocked only by critical automated regressions, security issues or data-integrity problems.
- H06 first technical tranche completed: shared controls and state components use canonical `Dimens` tokens; debug and isolated E2E builds, unit tests and lint passed. Next H06 work should extend the same tokens only where a concrete inconsistency is found.
- H06 first technical tranche completed: shared controls and state components use canonical `Dimens` tokens; debug and isolated E2E builds, unit tests and lint passed. Next H06 work should extend the same tokens only where a concrete inconsistency is found.

## Status strategy update

- H04 Community 2.0 — `TECHNICALLY_VERIFIED`; Android administrative UI is `USER_ACCEPTANCE_PENDING`. PostgreSQL runtime concurrency remains unconfirmed.
- H05 Profile 2.0 — `TECHNICALLY_VERIFIED` for implementation and automated checks; manual device acceptance is `USER_ACCEPTANCE_PENDING`.
- H06 Design System 2.0 — `IN_PROGRESS`: consolidate existing Compose tokens/components, state surfaces, themes, accessibility and motion without introducing a parallel system.
- H06 is not blocked by pending manual acceptance. It is blocked only by critical automated regressions, security issues or data-integrity problems.
