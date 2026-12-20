# HealthApp — подтверждённая архитектура

## Health Connect integration boundary

Health Connect remains a single Android integration path centered on `HealthConnectReader`, `HealthConnectForegroundSync` and `HealthConnectSyncWorker`; the existing `HealthConnectManager` is retained as a compatibility facade for registration/profile flows. The reader checks provider availability before creating a client, checks granted permissions on every read, reads each record type page-by-page, and normalizes timestamps as ISO instants before sending the existing import batch contract.

The import window uses a local non-sensitive checkpoint with a two-hour overlap after the last successful import. The overlap is intentional because the current backend contract does not carry Health Connect record IDs or deletion sets. The backend therefore deduplicates Health Connect records on repeated imports using user ownership, source, timestamp/period and metric/value identity. A future true change-token implementation requires an additive external-record identity and deletion contract; it must not be emulated through value-only deletion.

Supported mappings are documented in `PROJECT_STATUS.md`. Missing or revoked permissions produce a partial/needs-action state; missing records are not converted to zero values. Health Connect data is not forwarded to Receptoria or external AI services automatically.

## Системные границы

```text
Android Compose UI
  -> ViewModel / Repository
  -> Retrofit + OkHttp authenticated client
  -> FastAPI REST API
  -> SQLAlchemy session / domain services
  -> SQLite (local) or PostgreSQL-compatible production database
```

Внешние food providers используют отдельный Retrofit/OkHttp client с фиксированным внешним base URL. Внутренний dynamic base URL и Bearer authentication к нему не применяются.

## Backend

- FastAPI routers находятся в `HealthApp-back/backend/app/api`.
- SQLAlchemy модели находятся в `app/models`, общая metadata — `app.db.database.Base`.
- Alembic revisions находятся в `alembic/versions`; локальный dev startup дополнительно использует ограниченные `schema_patches` для старых SQLite-баз.
- Авторизация использует access/refresh JWT и dependency `get_current_user`.
- Транзакции выполняются через SQLAlchemy `Session`; endpoint обязан проверять ресурс и права до изменения данных.
- Social domain включает feed, friendships, challenges и clubs. Community расширяет существующий `Club` домен, не создавая параллельную сущность.

## Community domain

- `Club` хранит имя, visibility, creator и административные настройки.
- `ClubMember` хранит membership и роль `admin/member`; сервер является источником истины для прав.
- `ClubPost` хранит обсуждения, achievements и polls.
- `ClubComment` и `ClubPostReaction` отвечают за post interactions; reaction allowlist проверяется backend.
- Следующий слой должен добавить owner/admin/member lifecycle, заявки, moderation actions и audit events без переноса authorization только в Android.

## Android

- Приложение использует Kotlin, Jetpack Compose, Hilt, Retrofit/OkHttp, Room/локальное хранение и WorkManager; фактическое наличие каждого компонента проверяется по исходникам, а не только по целевому стеку.
- Навигация централизована в `core/navigation`; экраны организованы по feature-пакетам.
- `HealthApp` предоставляет WorkManager configuration с `HiltWorkerFactory`; runtime корректность требует проверки merged APK и Logcat.
- Сетевой слой должен различать внутренний authenticated client и external provider clients.

### Profile 2.0

- Профиль остаётся одним feature-модулем с существующим `ProfileViewModel`, repositories и централизованным `AppNavGraph`; отдельная параллельная архитектура не вводится.
- Landing screen организован как компактный hub с вкладками профиля, здоровья, сообщества и редких настроек. Персональная карточка содержит аватар, имя и явное действие редактирования.
- Интеграции доступны через единый `IntegrationsScreen`; Mi Band и Health Connect не дублируются отдельными ссылками на landing screen. Нереализованные или ограниченные интеграции не должны отображаться как бесшовно подключённые.
- Loading/error/success-состояния берутся из существующего `ProfileEditUiState`; сохранение и навигация используют текущие ViewModel/repository-контракты.

## Хранение и синхронизация

- Backend хранит пользовательские health records, social data и integration credentials в БД.
- Android использует локальное состояние/Room и WorkManager для фоновой синхронизации; offline queue и conflict policy требуют отдельной проверки.
- Health Connect является системным источником health records при наличии разрешений; его данные нельзя смешивать с неподтверждёнными BLE значениями без provenance.

## Аналитика и AI

- Analytics и recommendation services работают поверх нормализованных health records и должны указывать качество/полноту данных.
- AI meal plan и assistant не должны выдавать диагнозы, причинные выводы или гарантии результата.
- Для продуктов необходимы barcode validation, source provenance и обработка конфликтующих значений.

## Интеграции

- Health Connect: официальный Android API с runtime permissions.
- Mi Band: текущий BLE-путь является advanced/ограниченным и требует auth key; не считается бесшовной consumer-интеграцией.
- OpenFoodFacts/FatSecret: внешние клиенты без внутренней авторизации.

## Архитектурные ограничения

## Strategic boundary: HealthApp × Receptoria

- H09 Nutrition 2.0 is planned as a protected integration, not a shared codebase or a merged product.
- Receptoria remains an independent product with its own repository, backend, Telegram Bot and Telegram Mini App.
- Account linking is voluntary and must use an authenticated, scoped API with explicit user consent.
- Receptoria owns culinary/product data; HealthApp owns the health diary, nutrition diary and health-derived analytics.
- No integration is implemented in the current iteration; future contracts must minimize health-data transfer and preserve independent product operation.

- Не добавлять новый persistence или network abstraction без измеримой причины.
- Не смешивать UI redesign, device integration и database migration в один необозримый diff.
- Любое изменение контракта фиксировать тестом и проверять совместимость Android/backend.
