"""Optimistic concurrency for offline diary writes."""

import sqlalchemy as sa
from alembic import op

revision = "0009_diary_revisions"
down_revision = "0008_health_connect_records"
branch_labels = None
depends_on = None

TABLES = ("activity_records", "sleep_records", "meal_records", "hydration_records", "user_states")


def upgrade() -> None:
    inspector = sa.inspect(op.get_bind())
    for table in TABLES:
        if "revision" not in {c["name"] for c in inspector.get_columns(table)}:
            op.add_column(table, sa.Column("revision", sa.Integer, nullable=False, server_default="1"))


def downgrade() -> None:
    for table in TABLES:
        op.drop_column(table, "revision")
