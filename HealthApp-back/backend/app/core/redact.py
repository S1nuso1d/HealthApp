"""Маскирование чувствительных значений в логах (email, токены, коды, пароли)."""

from __future__ import annotations

import logging
import re

_EMAIL = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")
_BEARER = re.compile(r"(?i)\bBearer\s+[A-Za-z0-9._~+/=-]+")
_JWT = re.compile(r"\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b")
_URL_QUERY = re.compile(r"(?i)(https?://[^\s\"'<>?]+)\?[^\s\"'<>]+")
_SECRET_PAIR = re.compile(
    r"(?i)\b(password|passwd|pwd|token|secret|api[_-]?key|code|пароль|код)\b(\s*[:=]\s*)([^\s,;&\"']+)"
)


def redact(text: str) -> str:
    """Заменяет email, JWT/Bearer-токены и значения вида password=..., code=... на маркеры."""
    text = _URL_QUERY.sub(r"\1?[hidden]", text)
    text = _BEARER.sub("Bearer [token]", text)
    text = _JWT.sub("[jwt]", text)
    text = _SECRET_PAIR.sub(lambda m: f"{m.group(1)}{m.group(2)}[hidden]", text)
    return _EMAIL.sub("[email]", text)


class RedactingFilter(logging.Filter):
    """Фильтр обработчика логов: чистит сообщение до форматирования."""

    def filter(self, record: logging.LogRecord) -> bool:
        try:
            record.msg = redact(record.getMessage())
            record.args = None
        except Exception:  # noqa: BLE001 — логирование не должно падать из-за фильтра
            pass
        return True
