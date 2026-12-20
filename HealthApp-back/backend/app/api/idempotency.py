"""Повторная отправка без дублей: заголовок Idempotency-Key для создания записей."""

from __future__ import annotations

import json
import re
from datetime import datetime, timedelta, timezone
from typing import Any

from fastapi import Depends, HTTPException, Request
from sqlalchemy.orm import Session
from sqlalchemy.orm.exc import StaleDataError

from app.api.deps import get_current_user
from app.db.database import get_db
from app.db.diary_lock import lock_diary_owner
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
        # Preserve existing POST keys. PUT and DELETE share a URL, never a response.
        prefix = "" if request.method == "POST" else request.method + " "
        self.scope = (prefix + request.url.path)[:200]
        self.if_match = request.headers.getlist("If-Match")
        if self.key:
            lock_diary_owner(db, self.user_id)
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

    def check_revision(self, obj: Any) -> None:
        if not self.if_match:
            return
        if len(self.if_match) != 1 or not re.fullmatch(r'"[1-9][0-9]{0,9}"', self.if_match[0]):
            raise HTTPException(422, "Некорректный If-Match")
        if self.if_match[0] != f'"{obj.revision}"':
            raise HTTPException(412, "Запись уже изменена")

    def save(self, obj: Any, schema: Any) -> Any:
        if obj.id is not None:
            # Even a PUT with unchanged values must perform a version-checked UPDATE.
            obj.revision += 1
        self.db.add(obj)
        return self._commit(obj, schema)

    def delete(self, obj: Any, message: str) -> dict:
        self.check_revision(obj)
        self.db.delete(obj)
        return self._commit({"message": message})

    def _commit(self, obj: Any, schema: Any = None) -> Any:
        try:
            self.db.flush()
            if schema is not None:
                self.db.refresh(obj)
                result = schema.model_validate(obj)
            else:
                result = obj
            if self.key:
                payload = result.model_dump(mode="json") if schema else result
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
            self.db.commit()
            return result
        except StaleDataError as exc:
            self.db.rollback()
            raise HTTPException(412, "Запись уже изменена") from exc
