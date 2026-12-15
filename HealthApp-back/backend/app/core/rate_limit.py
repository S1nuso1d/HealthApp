"""Ограничение частоты запросов для чувствительных эндпоинтов.

Счётчики живут в памяти процесса, поэтому лимит действует на один воркер uvicorn.
Для одного инстанса (текущий сценарий развёртывания) этого достаточно и не требует
Redis. При масштабировании на несколько воркеров счётчики нужно вынести в Redis.
"""

import threading
import time
from collections import defaultdict, deque

from fastapi import HTTPException, Request, status

from app.core.config import settings


def _parse_rule(rule: str, fallback: tuple[int, int]) -> tuple[int, int]:
    """"10/60" -> (10 запросов, 60 секунд)."""
    try:
        limit_raw, window_raw = rule.split("/", 1)
        limit, window = int(limit_raw), int(window_raw)
        if limit > 0 and window > 0:
            return limit, window
    except (ValueError, AttributeError):
        pass
    return fallback


class SlidingWindowLimiter:
    def __init__(self) -> None:
        self._hits: dict[str, deque[float]] = defaultdict(deque)
        self._lock = threading.Lock()

    def check(self, key: str, limit: int, window_seconds: int) -> int:
        """Возвращает 0, если запрос разрешён, иначе число секунд до разблокировки."""
        now = time.monotonic()
        cutoff = now - window_seconds
        with self._lock:
            hits = self._hits[key]
            while hits and hits[0] < cutoff:
                hits.popleft()
            if len(hits) >= limit:
                return max(1, int(hits[0] + window_seconds - now) + 1)
            hits.append(now)
            self._maybe_prune(now)
            return 0

    def _maybe_prune(self, now: float, max_keys: int = 5000) -> None:
        """Чистит ключи, по которым давно не было запросов (иначе словарь растёт вечно)."""
        if len(self._hits) <= max_keys:
            return
        for k in [k for k, q in self._hits.items() if not q or now - q[-1] > 3600]:
            self._hits.pop(k, None)

    def reset(self) -> None:
        with self._lock:
            self._hits.clear()


limiter = SlidingWindowLimiter()


def _client_ip(request: Request) -> str:
    """IP клиента. X-Forwarded-For учитывается только за доверенными прокси.

    Прокси дописывает адрес соединения в КОНЕЦ списка, а левые элементы пишет сам
    клиент — поэтому берём N-й справа, где N = TRUSTED_PROXY_COUNT.
    """
    proxies = settings.TRUSTED_PROXY_COUNT
    if proxies > 0:
        parts = [p.strip() for p in request.headers.get("x-forwarded-for", "").split(",") if p.strip()]
        if len(parts) >= proxies:
            return parts[-proxies]
    return request.client.host if request.client else "unknown"


def _client_key(request: Request, scope: str) -> str:
    return f"{scope}:{_client_ip(request)}"


def enforce_key_limit(key: str, rule: str, fallback: tuple[int, int] = (5, 900)) -> None:
    """Лимит по произвольному ключу (например, по email), а не по IP.

    Нужен там, где атакующий может менять IP: подбор кода из письма, повторная
    отправка писем на чужой адрес.
    """
    if not settings.RATE_LIMIT_ENABLED:
        return
    limit, window = _parse_rule(rule, fallback)
    retry_after = limiter.check(key, limit, window)
    if retry_after:
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Слишком много попыток. Попробуйте позже.",
            headers={"Retry-After": str(retry_after)},
        )


def rate_limit(scope: str, rule: str, fallback: tuple[int, int] = (10, 60)):
    """Зависимость FastAPI: ограничивает запросы по IP в рамках одного scope."""
    limit, window = _parse_rule(rule, fallback)

    def dependency(request: Request) -> None:
        if not settings.RATE_LIMIT_ENABLED:
            return
        retry_after = limiter.check(_client_key(request, scope), limit, window)
        if retry_after:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Слишком много запросов. Попробуйте позже.",
                headers={"Retry-After": str(retry_after)},
            )

    return dependency


auth_rate_limit = rate_limit("auth", settings.RATE_LIMIT_AUTH, (10, 60))
upload_rate_limit = rate_limit("upload", settings.RATE_LIMIT_UPLOAD, (30, 60))
ai_rate_limit = rate_limit("ai", settings.RATE_LIMIT_AI, (20, 60))
