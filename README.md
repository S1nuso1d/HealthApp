# HealthApp

Персональный дневник здоровья для Android: сон, питание, вода, активность, самочувствие и персональная аналитика. Серверная часть — FastAPI; мобильный интерфейс — Kotlin + Jetpack Compose.

> **Статус:** интеграционный кандидат на базе v13. Это прототип, не медицинское изделие. Аналитические выводы и ответы ИИ не являются диагнозом и не заменяют консультацию специалиста.

## Что входит

- Android-клиент и Wear OS-модуль.
- FastAPI REST API, PostgreSQL/SQLite, SQLAlchemy и Alembic.
- Дневники сна, питания, гидратации, активности и самочувствия.
- Health Connect, офлайн-очередь и повторная синхронизация.
- ИИ-помощник и аналитика взаимосвязей на основе дневника.
- Каталог продуктов, штрихкоды и OCR пищевых этикеток.
- Профиль, цели, лекарства, достижения и социальные функции.

## Структура

```text
HealthApp-back/       FastAPI, Alembic, Docker Compose, backend tests
HealtApp-front/       Android и Wear OS
.github/workflows/    CI: backend, PostgreSQL migrations, Android
/docs/                запуск, релизный чек-лист и документация
```

## Быстрый запуск backend (Windows PowerShell)

```powershell
cd HealthApp-back\backend
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
copy .env.example .env
```

Заполни локальные `SECRET_KEY` и `DATA_ENCRYPTION_KEY`, затем:

```powershell
uvicorn app.main:app --reload --host 127.0.0.1 --port 8001
```

Swagger в режиме разработки: `http://127.0.0.1:8001/docs`.

Подробная инструкция, команды для Windows и типичные ошибки: [`docs/LAUNCH_RU.md`](docs/LAUNCH_RU.md).

## Запуск Android

Нужны Android Studio, JDK 17 и Android SDK 36. Создай `HealtApp-front/local.properties` по примеру `local.properties.example`, укажи `sdk.dir`, затем открой каталог `HealtApp-front` в Android Studio.

## Проверки

CI объединяет несколько уровней контроля:

1. Backend Ruff и pytest.
2. Применение Alembic-миграций к PostgreSQL 16, затем повторный `upgrade head`.
3. Kotlin compile, Android unit tests, lint и release-сборка с R8.

Локальный порядок и критерии приёмки: [`docs/INTEGRATION_V13_TESTS.md`](docs/INTEGRATION_V13_TESTS.md).

## Перед production

Не используй тестовые ключи. Создай отдельные секреты, настрой HTTPS, проверь PostgreSQL migrations на копии рабочей БД, разрешения Health Connect, политику конфиденциальности, согласия на обработку данных и процесс удаления аккаунта. Смотри [`docs/RELEASE_CHECKLIST.md`](docs/RELEASE_CHECKLIST.md).


## HealthApp V5 QA

[Запуск и обновление QA через PowerShell (Windows)](docs/LAUNCH_QA_RU.md).
