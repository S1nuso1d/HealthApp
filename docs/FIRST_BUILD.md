# Первая сборка и проверка

> **Отчёт самопроверки (что подтверждено, что исправлено, что открыто): `docs/SELF_AUDIT_RU.md`.**
>
> **Пошаговый запуск на русском (команды и примерный вывод консоли): `docs/LAUNCH_RU.md`.** Этот файл — список того, что проверять.


Почти весь Android-код и значительная часть backend-кода написаны без запуска. Этот файл — порядок действий и список мест, где вероятнее всего потребуются правки.

## 1. Backend
```
cd HealthApp-back/backend
python -m venv .venv && source .venv/bin/activate      # Windows: .venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env                                     # задайте SECRET_KEY и DATA_ENCRYPTION_KEY
pytest -q
```
- Для теста фото-этикетки нужен Tesseract (`tesseract-ocr`, для русского ещё `tesseract-ocr-rus`); без него тест пропускается.
- **Тесты, которые я менял или добавлял и НЕ запускал с БД:** `test_password_reset.py`, `test_pagination.py`, `test_app_version_gate.py`, `test_security_hardening.py`, `test_barcode_resolution.py`, `test_day_tags.py` (API-часть), `test_idempotency.py`, `test_catalog_integrity.py`, `test_weekly_story.py` (эндпоинт), `test_label_ocr.py` (эндпоинт).
- **Старые тесты с перестроенными данными** (вечерние привычки → сон *следующей* ночи): `test_cross_factor_insights.py`, `test_tonight_experiments.py`. Если упадут — пришлите вывод.
- Миграции на копии боевой БД, дважды (должно быть идемпотентно): `alembic upgrade head` (применит `0002_schema_catch_up`, `0003_day_tags`, `0004_composite_indexes`, `0005_idempotency_keys`).
- Запуск: `uvicorn app.main:app --reload`, откройте `/docs`.

## 2. Android
```
cd HealtApp-front
cp local.properties.example local.properties             # PROD_API_BASE_URL должен быть https:// для release
./gradlew testDebugUnitTest assembleDebug
```
- Release-сборка намеренно падает, если `PROD_API_BASE_URL` не https.
- **Файлы, где ошибка компиляции вероятнее всего** (они сложнее остальных, а компилятора у меня не было):
  `core/ui/components/AppBottomNavigation.kt`, `core/ui/design/BalanceRing.kt`, `features/dashboard/ui/components/TodayMetricGrid.kt`,
  `features/dashboard/ui/DashboardClassicScreen.kt`, `features/meal/ui/components/FoodCatalogSheets.kt`, `features/meal/ui/LabelCapture.kt`,
  `features/insights/ui/InfluenceFactorsScreen.kt`, `data/network/interceptor/TokenAuthenticator.kt`, `core/telemetry/CrashReporting.kt`,
  `features/profile/ui/components/ProfileBodyStatsCard.kt`.
- Присылайте текст ошибок компилятора целиком — исправлять по ним быстро.

## 3. Новые настройки (`.env`)
| Переменная | Назначение |
|---|---|
| `SECRET_KEY` | подпись токенов (обязательно в production) |
| `DATA_ENCRYPTION_KEY` | шифрование токенов интеграций в БД; задайте до первого запуска миграции 0002 |
| `TRUSTED_PROXY_COUNT` | число доверенных прокси перед API (nginx = 1); иначе `X-Forwarded-For` игнорируется |
| `APP_MIN_VERSION_CODE` / `APP_LATEST_VERSION_CODE` / `APP_STORE_URL` | принудительное обновление (0 = выключено) |
| `FATSECRET_REGION` / `FATSECRET_LANGUAGE` | региональные данные FatSecret (например `RU` / `ru`) |

## 4. Новые эндпоинты
| Метод и путь | Что делает |
|---|---|
| `POST /auth/forgot-password` → `POST /auth/reset-password` | сброс пароля по коду из письма |
| `GET /meta/app-config` | минимальная и последняя версия приложения |
| `GET/PUT/DELETE /day-tags` | пометки дней: ill / travel / stress |
| `GET /analytics/weekly-story` | итоги недели из ваших данных |
| `POST /meal/label/ocr`, `POST /meal/label/parse` | фото или текст этикетки → КБЖУ на 100 г |
| `limit` / `offset` + заголовок `X-Has-More` | постраничная выдача истории еды, воды, сна, активности, состояний, показателей здоровья |

## 5. Что сделано, но не проверено
Всё из `RELEASE_CHECKLIST.md` → «Тест-план перед отправкой», плюс: пометка «Болею» (тихий день), «Мягкий режим», фото этикетки, ярлыки и плитка «Вода +250 мл», индикатор офлайна, окно «Нужно обновить приложение».

## 6. Что осталось (дорожная карта)
1. Перерисовка экранов сна, воды, активности и питания (нужны скриншоты или результат сборки).
2. Перенос ~3 000 русских строк из кода в `strings.xml`: по одному разделу вместе с перерисовкой.
3. Мягкий режим на экранах питания и в тексте ИИ-коуча, серии дней.
4. Ссылка для врача (срок жизни, отзыв, журнал доступа), «спросить свои данные», сравнение с собой в прошлом, «как вчера» и избранное.
5. Шифрование токенов и офлайн-очереди на устройстве (Keystore), идемпотентность записей, часовые пояса, локализация, тесты Android.
