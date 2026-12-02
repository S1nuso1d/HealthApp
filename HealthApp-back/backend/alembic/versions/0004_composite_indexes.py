"""Составные индексы (user_id, время) для самых больших таблиц.

Запросы «записи пользователя за период, новые сверху» без них читают индекс только по user_id
и сортируют в памяти — медленно, когда у пользователя тысячи записей Health Connect.

Revision ID: 0004_composite_indexes
Revises: 0003_day_tags
"""

from __future__ import annotations

from typing import Sequence, Union

import sqlalchemy as sa
from alembic import op

revision: str = "0004_composite_indexes"
down_revision: Union[str, None] = "0003_day_tags"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None

_INDEXES = (
    ("user_states", "ix_user_states_user_record_time", ["user_id", "record_time"]),
    ("health_samples", "ix_health_samples_user_recorded_at", ["user_id", "recorded_at"]),
)


def upgrade() -> None:
    inspector = sa.inspect(op.get_bind())
    for table, name, columns in _INDEXES:
        if not inspector.has_table(table):
            continue
        if name not in {i["name"] for i in inspector.get_indexes(table)}:
            op.create_index(name, table, columns)


def downgrade() -> None:
    for table, name, _ in _INDEXES:
        op.drop_index(name, table_name=table)
