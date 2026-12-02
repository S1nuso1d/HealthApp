"""Тесты исправлений безопасности: прокси-заголовки, лимит по email, длина пароля."""

import pytest
from fastapi import HTTPException
from starlette.requests import Request

from app.core import rate_limit
from app.core.config import settings
from app.core.rate_limit import enforce_key_limit, limiter
from app.core.security import get_password_hash, verify_password
from app.schemas.user import UserCreate


def _request(headers=None, client=("10.0.0.5", 1234)) -> Request:
    scope = {
        "type": "http",
        "headers": [(k.lower().encode(), v.encode()) for k, v in (headers or {}).items()],
        "client": client,
    }
    return Request(scope)


def test_forwarded_for_is_ignored_without_trusted_proxy(monkeypatch):
    monkeypatch.setattr(settings, "TRUSTED_PROXY_COUNT", 0)
    request = _request({"X-Forwarded-For": "1.2.3.4"})
    assert rate_limit._client_ip(request) == "10.0.0.5"


def test_forwarded_for_takes_rightmost_entry_behind_one_proxy(monkeypatch):
    monkeypatch.setattr(settings, "TRUSTED_PROXY_COUNT", 1)
    request = _request({"X-Forwarded-For": "6.6.6.6, 203.0.113.9"})
    assert rate_limit._client_ip(request) == "203.0.113.9"


def test_key_limit_blocks_after_limit(monkeypatch):
    monkeypatch.setattr(settings, "RATE_LIMIT_ENABLED", True)
    limiter.reset()
    enforce_key_limit("test:a@example.com", "2/60")
    enforce_key_limit("test:a@example.com", "2/60")
    with pytest.raises(HTTPException) as exc:
        enforce_key_limit("test:a@example.com", "2/60")
    assert exc.value.status_code == 429
    limiter.reset()


def test_password_over_72_bytes_is_rejected_by_schema():
    with pytest.raises(ValueError):
        UserCreate(email="user@example.com", password="я" * 40)  # 80 байт
    UserCreate(email="user@example.com", password="я" * 36)  # ровно 72 байта


def test_verify_password_does_not_crash_on_too_long_input():
    hashed = get_password_hash("secret123")
    assert verify_password("я" * 40, hashed) is False
