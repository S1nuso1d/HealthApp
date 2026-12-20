"""Track Health Connect identity and deletions independently of diary row IDs."""

import sqlalchemy as sa
from alembic import op

revision = "0008_health_connect_records"
down_revision = "0007_community_lifecycle"
branch_labels = None
depends_on = None

TABLES = ("activity_records", "sleep_records", "meal_records", "hydration_records", "health_samples")


def upgrade() -> None:
    inspector = sa.inspect(op.get_bind())
    if not inspector.has_table("health_connect_records"):
        op.create_table(
            "health_connect_records",
            sa.Column("id", sa.Integer, primary_key=True),
            sa.Column("user_id", sa.Integer, sa.ForeignKey("users.id", ondelete="CASCADE"),
                      nullable=False),
            sa.Column("source_type", sa.String(32), nullable=False),
            sa.Column("source_provider", sa.String(32), nullable=False),
            sa.Column("record_type", sa.String(128), nullable=False),
            sa.Column("external_id", sa.String(512), nullable=False),
            sa.Column("source_application", sa.String(255)),
            sa.Column("entity_type", sa.String(32), nullable=False),
            sa.Column("modified_at", sa.String(30), nullable=False),
            sa.Column("deleted", sa.Boolean, nullable=False),
            sa.UniqueConstraint("user_id", "source_type", "source_provider", "record_type",
                                "external_id", name="uq_health_connect_owner_record"),
        )
    for table in TABLES:
        if "health_connect_id" not in {c["name"] for c in inspector.get_columns(table)}:
            # SQLite supports an inline nullable reference without recreating the table.
            op.execute(f"ALTER TABLE {table} ADD COLUMN health_connect_id INTEGER "
                       "REFERENCES health_connect_records(id) ON DELETE SET NULL")
        index = f"ix_{table}_health_connect_id"
        if index not in {idx["name"] for idx in inspector.get_indexes(table)}:
            op.create_index(index, table, ["health_connect_id"], unique=True)


def downgrade() -> None:
    for table in TABLES:
        op.drop_index(f"ix_{table}_health_connect_id", table_name=table)
        with op.batch_alter_table(table) as batch:
            batch.drop_column("health_connect_id")
    op.drop_table("health_connect_records")
