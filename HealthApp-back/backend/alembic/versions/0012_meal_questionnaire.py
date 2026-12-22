"""Store the owner's meal questionnaire separately from legacy profile settings."""

import sqlalchemy as sa
from alembic import op


revision = "0012_meal_questionnaire"
down_revision = "0011_feed_interaction_policy"
branch_labels = None
depends_on = None


def upgrade() -> None:
    # Historical bootstrap creates tables from current ORM metadata.
    if not sa.inspect(op.get_bind()).has_table("meal_preferences"):
        op.create_table(
            "meal_preferences",
            sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), primary_key=True),
            sa.Column("snapshot", sa.JSON(), nullable=False),
        )


def downgrade() -> None:
    op.drop_table("meal_preferences")
