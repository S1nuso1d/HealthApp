"""Catch-up: колонки/таблицы, добавленные после 0001, и шифрование токенов интеграций.

Revision ID: 0002_schema_catch_up
Revises: 0001_initial
Create Date: 2026-10-27

Почему эта ревизия нужна: 0001 создаёт схему из моделей «на момент запуска», а в
разработке новые колонки добавлялись через app/db/schema_patches.py, который в
production не вызывается. Из-за этого production-БД, созданная на 0001, не получала
новые колонки. Здесь они дозаливаются идемпотентно (повторный запуск безопасен).

Начиная с этой ревизии все изменения схемы — только через
`alembic revision --autogenerate -m "..."`, а schema_patches.py больше не расширяется.
"""

from __future__ import annotations

from typing import Sequence, Union

from alembic import op
from sqlalchemy import text

revision: str = "0002_schema_catch_up"
down_revision: Union[str, None] = "0001_initial"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    from app.db.database import Base
    import app.models  # noqa: F401
    from app.db.schema_patches import apply_lightweight_schema_patches

    bind = op.get_bind()
    # Новые таблицы (существующие create_all не трогает)
    Base.metadata.create_all(bind=bind)
    # Недостающие колонки и индексы в старых таблицах (идемпотентно)
    apply_lightweight_schema_patches(bind=bind)

    # Шифруем ранее сохранённые открытые токены интеграций
    from app.core.crypto import PREFIX, encrypt_value

    rows = bind.execute(
        text("SELECT id, access_token, access_secret FROM integration_credentials")
    ).fetchall()
    for row_id, token, secret in rows:
        new_token = token if (token or "").startswith(PREFIX) else encrypt_value(token or "")
        new_secret = secret if (secret or "").startswith(PREFIX) else encrypt_value(secret or "")
        if (new_token, new_secret) != (token, secret):
            bind.execute(
                text(
                    "UPDATE integration_credentials "
                    "SET access_token = :t, access_secret = :s WHERE id = :i"
                ),
                {"t": new_token, "s": new_secret, "i": row_id},
            )


def downgrade() -> None:
    # Откат намеренно пустой: удаление колонок/шифрования могло бы уничтожить данные.
    pass
