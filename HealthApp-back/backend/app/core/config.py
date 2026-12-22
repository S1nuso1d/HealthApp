import os
from pathlib import Path

from dotenv import load_dotenv

# Корень пакета backend (каталог, где лежит папка `app/`) — сюда же клади `.env`
_BACKEND_ROOT = Path(__file__).resolve().parent.parent.parent

# Явные пути (не зависят от cwd). Сначала родитель, потом backend — значения из `backend/.env` важнее.
# override=True: пустая SMTP_HOST в системных переменных IDE не «перебивает» файл .env
# В production (Docker/compose) реальные переменные окружения важнее файла .env:
# иначе забытый в образе .env молча перебьёт SECRET_KEY, DATABASE_URL и т.п.
_IS_PROD_ENV = os.getenv("APP_ENV", "").strip().lower() in {"production", "prod"}
load_dotenv(_BACKEND_ROOT.parent / ".env", override=not _IS_PROD_ENV)
load_dotenv(_BACKEND_ROOT / ".env", override=not _IS_PROD_ENV)


def _env_strip(name: str, default: str = "") -> str:
    """Убирает пробелы, BOM и окружающие кавычки из .env."""
    raw = os.getenv(name, default)
    if raw is None:
        return ""
    s = str(raw).strip().strip("\ufeff")
    if len(s) >= 2 and s[0] == s[-1] and s[0] in {'"', "'"}:
        s = s[1:-1].strip()
    return s


DEV_SECRET_KEY = "super-secret-key"


def _env_bool(name: str, default: bool) -> bool:
    raw = _env_strip(name)
    if not raw:
        return default
    return raw.lower() in {"1", "true", "yes", "on"}


def _env_list(name: str, default: list[str]) -> list[str]:
    raw = _env_strip(name)
    if not raw:
        return list(default)
    return [item.strip() for item in raw.split(",") if item.strip()]


class Settings:
    PROJECT_NAME: str = os.getenv("PROJECT_NAME", "HealthApp API")

    # dev | production. В production небезопасные дефолты приводят к отказу старта.
    APP_ENV: str = (_env_strip("APP_ENV") or "dev").lower()

    DATABASE_URL: str = os.getenv(
        "DATABASE_URL",
        "sqlite:///./healthapp.db"
    )

    # Не меняйте между перезапусками, если не хотите инвалидировать все JWT в клиентах.
    SECRET_KEY: str = os.getenv("SECRET_KEY", DEV_SECRET_KEY)
    ALGORITHM: str = os.getenv("ALGORITHM", "HS256")
    ACCESS_TOKEN_EXPIRE_MINUTES: int = int(
        os.getenv("ACCESS_TOKEN_EXPIRE_MINUTES", "60")
    )
    REFRESH_TOKEN_EXPIRE_DAYS: int = int(
        os.getenv("REFRESH_TOKEN_EXPIRE_DAYS", "30")
    )

    # CORS: в dev — «*», в production перечисли домены через запятую в ALLOWED_ORIGINS.
    ALLOWED_ORIGINS: list[str] = _env_list("ALLOWED_ORIGINS", ["*"])

    # Ограничение частоты запросов (in-process, на один воркер uvicorn)
    RATE_LIMIT_ENABLED: bool = _env_bool("RATE_LIMIT_ENABLED", True)
    # Сколько доверенных реверс-прокси стоит перед API (nginx, Caddy, облачный LB).
    # 0 — заголовок X-Forwarded-For игнорируется целиком: его может подделать любой клиент
    # и обойти лимиты. Если за одним nginx — поставь 1.
    TRUSTED_PROXY_COUNT: int = int(_env_strip("TRUSTED_PROXY_COUNT") or "0")

    # Принудительное обновление Android-приложения (см. app/core/app_version.py).
    # Версии ниже APP_MIN_VERSION_CODE получают 426 и экран «Обновите приложение».
    APP_MIN_VERSION_CODE: int = int(_env_strip("APP_MIN_VERSION_CODE") or "0")
    APP_LATEST_VERSION_CODE: int = int(_env_strip("APP_LATEST_VERSION_CODE") or "0")
    APP_STORE_URL: str = _env_strip("APP_STORE_URL") or "https://play.google.com/store/apps/details?id=com.healthapp.android"
    # Формат "запросов/секунд" для чувствительных эндпоинтов
    RATE_LIMIT_AUTH: str = _env_strip("RATE_LIMIT_AUTH") or "10/60"
    RATE_LIMIT_UPLOAD: str = _env_strip("RATE_LIMIT_UPLOAD") or "30/60"
    RATE_LIMIT_AI: str = _env_strip("RATE_LIMIT_AI") or "20/60"

    # Логи: json удобен для сборщиков (Loki/ELK), text — для локальной разработки
    LOG_LEVEL: str = (_env_strip("LOG_LEVEL") or "INFO").upper()
    LOG_FORMAT: str = (_env_strip("LOG_FORMAT") or "text").lower()

    @property
    def is_production(self) -> bool:
        return self.APP_ENV in {"production", "prod"}

    # LLM / Ollama
    LLM_ENABLED: bool = os.getenv("LLM_ENABLED", "true").lower() == "true"
    LLM_PROVIDER: str = os.getenv("LLM_PROVIDER", "ollama")
    LLM_BASE_URL: str = os.getenv(
        "LLM_BASE_URL",
        "http://127.0.0.1:11434",
    )
    LLM_MODEL_NAME: str = os.getenv("LLM_MODEL_NAME", "qwen2.5:14b")
    # Отдельная модель для плана питания (7b быстрее 14b в 2–3 раза)
    LLM_MEAL_PLAN_MODEL: str = _env_strip("LLM_MEAL_PLAN_MODEL") or os.getenv(
        "LLM_MODEL_NAME", "qwen2.5:14b"
    )
    # Распознавание еды по фото требует модель со зрением. Текстовая модель
    # (по умолчанию qwen2.5) картинку не увидит, поэтому она задаётся отдельно:
    # для Ollama это, например, llama3.2-vision или qwen2.5vl.
    LLM_VISION_MODEL_NAME: str = _env_strip("LLM_VISION_MODEL_NAME") or os.getenv(
        "LLM_VISION_MODEL_NAME", "llama3.2-vision"
    )
    LLM_TIMEOUT_SECONDS: int = int(os.getenv("LLM_TIMEOUT_SECONDS", "120"))
    LLM_TEMPERATURE: float = float(os.getenv("LLM_TEMPERATURE", "0.3"))
    LLM_API_KEY: str = _env_strip("LLM_API_KEY")

    # AI Safety / fallback
    AI_FALLBACK_ENABLED: bool = os.getenv(
        "AI_FALLBACK_ENABLED",
        "true"
    ).lower() == "true"
    AI_MAX_PROMPT_CHARS: int = int(os.getenv("AI_MAX_PROMPT_CHARS", "16000"))

    # Локальная таймзона для советов ИИ (сон, вода, активность по времени суток)
    APP_TIMEZONE: str = os.getenv("APP_TIMEZONE", "Europe/Moscow")

    # Receptoria: server-only, disabled by default; separate opt-in for diary writes.
    RECEPTORIA_ENABLED: bool = _env_bool("RECEPTORIA_ENABLED", False)
    RECEPTORIA_IMPORT_ENABLED: bool = _env_bool("RECEPTORIA_IMPORT_ENABLED", False)
    RECEPTORIA_BASE_URL: str = _env_strip("RECEPTORIA_BASE_URL")
    RECEPTORIA_SERVICE_TOKEN: str = _env_strip("RECEPTORIA_SERVICE_TOKEN")
    RECEPTORIA_BOT_USERNAME: str = _env_strip("RECEPTORIA_BOT_USERNAME")

    # FatSecret Platform (OAuth 1.0) — ключи приложения с https://platform.fatsecret.com/api/
    # Публичные методы (foods.search и т.д.) подписываются только consumer key/secret.
    FATSECRET_CONSUMER_KEY: str = _env_strip("FATSECRET_CONSUMER_KEY")
    FATSECRET_CONSUMER_SECRET: str = _env_strip("FATSECRET_CONSUMER_SECRET")
    # Региональный набор продуктов FatSecret (например RU) и язык (ru). Без этих параметров
    # FatSecret отдаёт данные США на английском. Локализация доступна не на всех тарифах:
    # если тариф её не поддерживает, запрос автоматически повторяется без региона.
    FATSECRET_REGION: str = _env_strip("FATSECRET_REGION")
    FATSECRET_LANGUAGE: str = _env_strip("FATSECRET_LANGUAGE")

    # Почта: код регистрации / сброс пароля.
    # Надёжнее всего — Brevo HTTPS (BREVO_API_KEY): работает и с VPN, и без (порт 443).
    # SMTP (465/587) — запасной канал; провайдеры часто режут эти порты без VPN.
    # Если оба пустые — письма не уходят, код только в консоли сервера.
    BREVO_API_KEY: str = _env_strip("BREVO_API_KEY")
    BREVO_SENDER_EMAIL: str = _env_strip("BREVO_SENDER_EMAIL")
    BREVO_SENDER_NAME: str = _env_strip("BREVO_SENDER_NAME") or "HealthApp"
    SMTP_HOST: str = _env_strip("SMTP_HOST")
    SMTP_PORT: int = int(_env_strip("SMTP_PORT") or "587")
    SMTP_USER: str = _env_strip("SMTP_USER")
    SMTP_PASSWORD: str = _env_strip("SMTP_PASSWORD")
    SMTP_FROM: str = _env_strip("SMTP_FROM") or "noreply@healthapp.local"
    SMTP_USE_TLS: bool = _env_bool("SMTP_USE_TLS", True)
    # True = smtplib.SMTP_SSL (порт 465 у Mail.ru). Для 587 оставь false.
    SMTP_USE_SSL: bool = _env_bool("SMTP_USE_SSL", False)
    REGISTRATION_CODE_TTL_MINUTES: int = int(
        _env_strip("REGISTRATION_CODE_TTL_MINUTES") or "15"
    )

    # Аватары: файлы на диске, раздача только авторизованным GET /profile/me/avatar
    AVATAR_DIR_PATH: Path = Path(
        os.getenv("AVATAR_DIR", str(_BACKEND_ROOT / "uploads" / "avatars"))
    )
    AVATAR_MAX_BYTES: int = int(os.getenv("AVATAR_MAX_BYTES", str(5 * 1024 * 1024)))
    FOOD_IMAGES_DIR_PATH: Path = Path(
        os.getenv("FOOD_IMAGES_DIR", str(_BACKEND_ROOT / "uploads" / "food_images"))
    )
    # Картинки для распознавания блюда уходят в LLM — ограничиваем до аплоада
    FOOD_RECOGNITION_MAX_BYTES: int = int(
        os.getenv("FOOD_RECOGNITION_MAX_BYTES", str(8 * 1024 * 1024))
    )


settings = Settings()


def validate_settings(current: Settings = settings) -> list[str]:
    """Возвращает список проблем конфигурации.

    В production небезопасные значения — фатальны (см. `enforce_production_settings`),
    в dev остаются предупреждениями, чтобы не мешать локальному запуску.
    """
    problems: list[str] = []
    if current.SECRET_KEY == DEV_SECRET_KEY:
        problems.append(
            "SECRET_KEY равен дефолтному значению. Задай случайный ключ в .env: "
            "SECRET_KEY=$(python -c \"import secrets; print(secrets.token_urlsafe(48))\")"
        )
    elif len(current.SECRET_KEY) < 32:
        problems.append("SECRET_KEY короче 32 символов — используй длинный случайный ключ")
    if "*" in current.ALLOWED_ORIGINS:
        problems.append(
            "ALLOWED_ORIGINS разрешает любой источник. Перечисли домены через запятую."
        )
    if current.DATABASE_URL.startswith("sqlite"):
        problems.append(
            "DATABASE_URL указывает на SQLite. Для production используй PostgreSQL."
        )
    return problems


def enforce_production_settings(current: Settings = settings) -> None:
    """Падает при старте, если production запускают с dev-значениями."""
    if not current.is_production:
        return
    problems = validate_settings(current)
    if problems:
        listed = "\n  - ".join(problems)
        raise RuntimeError(
            "APP_ENV=production, но конфигурация небезопасна:\n  - " + listed
        )