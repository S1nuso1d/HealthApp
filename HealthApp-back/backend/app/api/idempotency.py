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
        self.replay_if_present()

    def replay_if_present(self) -> None:
        """Replay a completed matching request; safe to recheck after an owner lock."""
        previous = self._find_receipt()
        if previous is not None:
            raise IdempotentReplay(json.loads(previous.response_json))

    def _find_receipt(self) -> IdempotencyKey | None:
        if not self.key:
            return None
        return (
            self.db.query(IdempotencyKey)
            .filter_by(user_id=self.user_id, key=self.key, scope=self.scope)
            .first()
        )

    def commit_created(self, obj: Any, schema: Any) -> Any:
        """Atomically commit a new diary row and the response used for replay."""
        try:
            self.db.add(obj)
            self.db.flush()
            self.db.refresh(obj)
            output = schema.model_validate(obj)
            if self.key:
                self.db.add(IdempotencyKey(
                    user_id=self.user_id,
                    key=self.key,
                    scope=self.scope,
                    response_json=output.model_dump_json(),
                ))
                try:
                    self.db.flush()
                except IntegrityError:
                    # Roll back the losing diary row before looking up the winner.
                    self.db.rollback()
                    previous = self._find_receipt()
                    if previous is not None:
                        raise IdempotentReplay(json.loads(previous.response_json)) from None
                    raise
                cutoff = datetime.now(timezone.utc) - timedelta(days=KEEP_DAYS)
                self.db.query(IdempotencyKey).filter(
                    IdempotencyKey.user_id == self.user_id,
                    IdempotencyKey.created_at < cutoff,
                ).delete()
            self.db.commit()
        except Exception:
            self.db.rollback()
            raise
        return output

    def store(self, obj: Any, schema: Any) -> Any:
        """Запоминает результат (если ключ передан) и возвращает объект как есть."""
        if not self.key:
            return obj
        payload = schema.model_validate(obj).model_dump(mode="json")
        try:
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
            ).delete()
            self.db.commit()
        except IntegrityError:
            # Параллельный запрос с тем же ключом успел раньше — запись уже создана, лишнего не делаем
            self.db.rollback()
        return obj
