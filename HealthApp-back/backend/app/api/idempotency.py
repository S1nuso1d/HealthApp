"""Повторная отправка без дублей: заголовок Idempotency-Key для создания записей."""

from __future__ import annotations

import json
import re
from datetime import datetime, timedelta, timezone
from typing import Any

from fastapi import Depends, Request
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.models.idempotency_key import IdempotencyKey
from app.models.user import User

HEADER = "Idempotency-Key"
_KEY_RE = re.compile(r"^[A-Za-z0-9._:-]{8,80}$")
KEEP_DAYS = 14


class IdempotentReplay(Exception):
    """Запрос с этим ключом уже выполнялся: нужно вернуть прежний результат."""

    def __init__(self, payload: Any) -> None:
        self.payload = payload


class IdempotencyGuard:
    """Зависимость: если ключ уже встречался, сразу отдаёт сохранённый ответ."""

    def __init__(
        self,
        request: Request,
        db: Session = Depends(get_db),
        current_user: User = Depends(get_current_user),
    ) -> None:
        raw = request.headers.get(HEADER)
        self.key = raw if raw and _KEY_RE.match(raw) else None
        self.db = db
        self.user_id = current_user.id
        self.scope = request.url.path[:200]
        if self.key:
            row = (
                db.query(IdempotencyKey)
                .filter(
                    IdempotencyKey.user_id == self.user_id,
                    IdempotencyKey.key == self.key,
                    IdempotencyKey.scope == self.scope,
                )
                .first()
            )
            if row is not None:
                raise IdempotentReplay(json.loads(row.response_json))

    def store(self, obj: Any, schema: Any) -> Any:
        """Запоминает результат (если ключ передан) и возвращает объект как есть."""
        if not self.key:
            return obj
        payload = schema.model_validate(obj).model_dump(mode="json")
        try:
            # Не коммитим здесь: вызывающий endpoint должен зафиксировать основную
            # запись и ключ идемпотентности одной транзакцией.
            self.db.add(
                IdempotencyKey(
                    user_id=self.user_id,
                    key=self.key,
                    scope=self.scope,
                    response_json=json.dumps(payload, ensure_ascii=False),
                )
            )
            cutoff = datetime.now(timezone.utc) - timedelta(days=KEEP_DAYS)
            self.db.query(IdempotencyKey).filter(
                IdempotencyKey.user_id == self.user_id, IdempotencyKey.created_at < cutoff
            ).delete(synchronize_session=False)
            self.db.flush()
        except IntegrityError:
            # Два одинаковых запроса могли одновременно пройти первичную проверку.
            # Откат отменяет и основную запись, поэтому дубль не останется в БД.
            self.db.rollback()
            existing = (
                self.db.query(IdempotencyKey)
                .filter(
                    IdempotencyKey.user_id == self.user_id,
                    IdempotencyKey.key == self.key,
                    IdempotencyKey.scope == self.scope,
                )
                .first()
            )
            if existing is not None:
                raise IdempotentReplay(json.loads(existing.response_json))
            raise
        return obj
