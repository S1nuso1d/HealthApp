# Интеграционный кандидат HealthApp v13 — 5 ноября 2026

## Состав кандидата

- За основу взят полный исходный архив `HealthApp v13` (Android, Wear OS, FastAPI, миграции и документация).
- Сохранены архитектурные и продуктовые изменения v13: дневные пометки, недельная история, OCR пищевых этикеток, обновлённая аналитика, мягкий режим, принудительное обновление и офлайн-индикаторы.
- CI объединяет проверки стабильной GitHub-версии и новые проверки архива: backend lint/tests, PostgreSQL migrations (два последовательных `upgrade head`), Android debug compile/unit tests, Debug lint и Release R8.
- Внесено исправление идемпотентности: создание записи и сохранение `Idempotency-Key` теперь находятся в одной транзакции. При конфликте ключа транзакция новой записи откатывается, а сервер возвращает ранее сохранённый ответ.
- Добавлен регрессионный тест на гонку двух запросов с одинаковым ключом.

## Что уже проверено локально

- `python -m compileall -q app tests` — успешно после изменений.
- 40 независимых backend unit-тестов по статистике, недельной истории, OCR/штрихкодам, редактированию логов и sanitization — успешно; 2 endpoint-теста исключены из этого изолированного прогона.
- `alembic upgrade head` на временной SQLite-БД — успешно два раза подряд. Полноценную проверку PostgreSQL оставил для CI.
- Проверка diff/структуры выполняется при подготовке архива.

## Что пока не подтверждено

Текущая среда не имеет сетевого доступа для установки зависимостей и загрузки Gradle. Поэтому здесь не удалось запустить:

- backend `pytest` — отсутствуют `bcrypt` и `python-jose`;
- Android Gradle compile / unit tests / lint / release R8 — Gradle Wrapper не может загрузить дистрибутив;
- PostgreSQL migration job — локальный PostgreSQL в среде не поднят.

Эти проверки намеренно перенесены в GitHub Actions: они должны стать обязательным gate перед объединением кандидата с `main`.

## Порядок проверки на Windows

### 1. Backend

```powershell
cd HealthApp-back\backend
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
$env:APP_ENV = "dev"
$env:SECRET_KEY = "local-test-secret-key-change-before-use-0123456789"
$env:DATA_ENCRYPTION_KEY = "local-test-encryption-key-change-before-use"
python -m pytest -q
```

### 2. Миграции PostgreSQL

Запускать сначала на пустой тестовой БД, затем на копии данных, а не на единственной рабочей БД:

```powershell
cd HealthApp-back\backend
$env:DATABASE_URL = "postgresql+psycopg2://healthapp:healthapp@localhost:5432/healthapp"
alembic upgrade head
alembic upgrade head
```

### 3. Android

```powershell
cd HealtApp-front
copy local.properties.example local.properties
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug --no-daemon
.\gradlew.bat :app:assembleDebug --no-daemon
.\gradlew.bat :app:assembleRelease --no-daemon
```

Для реального Release укажи production `PROD_API_BASE_URL=https://...` и проверь подпись APK/AAB отдельно. Не используй тестовый адрес из CI для публикации.

## Критерии принятия

- Все backend tests зелёные, в том числе `test_idempotency.py`.
- PostgreSQL migration job проходит дважды на одной БД.
- Android compile, unit tests, lint и release R8 проходят.
- На устройстве вручную проверены регистрация/сброс пароля, offline queue, повторная синхронизация, дневники, загрузка фото этикетки, Health Connect, permissions и тёмная тема.
- Только после этого открывается обычный PR в `main`; автоматическое слияние не включать.

## Остаточные риски, которые не считаются исправленными

- Токены и очередь на устройстве требуют отдельной защиты через Android Keystore / шифрованное хранилище.
- Access-токен может оставаться действительным до истечения TTL после logout/смены пароля.
- Лимитер и WebSocket manager остаются локальными для одного процесса; для горизонтального масштабирования нужен Redis/pub-sub.
- Нужно довести пользовательские часовые зоны, адаптивность планшетов, TalkBack/contentDescription и локализацию.
- ИИ-инсайты должны показывать ограничения выборки и корреляцию, а не причинность; медицинские выводы и назначения запрещены.
