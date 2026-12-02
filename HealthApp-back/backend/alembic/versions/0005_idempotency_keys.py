"""Таблица idempotency_keys: повтор запроса не создаёт дубль записи.

Revision ID: 0005_idempotency_keys
Revises: 0004_composite_indexes
"""

from __future__ import annotations

from typing import Sequence, Union

from alembic import op

revision: str = "0005_idempotency_keys"
down_revision: Union[str, None] = "0004_composite_indexes"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    from app.models.idempotency_key import IdempotencyKey

    IdempotencyKey.__table__.create(op.get_bind(), checkfirst=True)


def downgrade() -> None:
    op.drop_table("idempotency_keys")
