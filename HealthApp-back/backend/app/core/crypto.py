"""Шифрование чувствительных значений в БД (токены сторонних сервисов).

Ключ берётся из DATA_ENCRYPTION_KEY. Если он не задан, ключ выводится из SECRET_KEY —
тогда смена SECRET_KEY сделает старые значения нечитаемыми (пользователю придётся
заново подключить сервис). Поэтому в production задайте отдельный DATA_ENCRYPTION_KEY:

    python -c "import secrets; print(secrets.token_urlsafe(48))"

Модуль не зависит от FastAPI/SQLAlchemy.
"""

from __future__ import annotations

import base64
import hashlib
import os

from cryptography.fernet import Fernet, InvalidToken

PREFIX = "enc1:"


def _fernet() -> Fernet:
    source = os.getenv("DATA_ENCRYPTION_KEY") or os.getenv("SECRET_KEY") or "super-secret-key"
    digest = hashlib.sha256(f"healthapp-data-v1:{source}".encode("utf-8")).digest()
    return Fernet(base64.urlsafe_b64encode(digest))


def encrypt_value(value: str) -> str:
    if value.startswith(PREFIX):
        return value
    return PREFIX + _fernet().encrypt(value.encode("utf-8")).decode("ascii")


def decrypt_value(value: str) -> str:
    """Расшифровывает значение. Старые строки без префикса возвращаются как есть.

    Если ключ сменился и расшифровать нельзя, возвращает пустую строку: вызывающий код
    должен трактовать это как «подключение недействительно, нужно подключить заново».
    """
    if not value.startswith(PREFIX):
        return value
    try:
        return _fernet().decrypt(value[len(PREFIX):].encode("ascii")).decode("utf-8")
    except InvalidToken:
        return ""
