"""Таблица day_tags: пометки дней (болезнь, поездка, стресс).

Revision ID: 0003_day_tags
Revises: 0002_schema_catch_up
"""

from __future__ import annotations

from typing import Sequence, Union

from alembic import op

revision: str = "0003_day_tags"
down_revision: Union[str, None] = "0002_schema_catch_up"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    from app.models.day_tag import DayTag

    DayTag.__table__.create(op.get_bind(), checkfirst=True)


def downgrade() -> None:
    op.drop_table("day_tags")
