"""Protect SQLite sleep intervals against concurrent writes."""
from alembic import op
from app.db.sleep_overlap import install_sleep_overlap

revision = "0006_sleep_overlap"
down_revision = "0005_idempotency_keys"
branch_labels = None
depends_on = None


def upgrade():
    install_sleep_overlap(op.get_bind())


def downgrade():
    if op.get_bind().dialect.name == "sqlite":
        for name in ("sleep_overlap_insert", "sleep_overlap_update"):
            op.execute(f"DROP TRIGGER IF EXISTS {name}")
