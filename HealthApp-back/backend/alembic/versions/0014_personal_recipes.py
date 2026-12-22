"""Store only HealthApp owner-authored recipes."""

import sqlalchemy as sa
from alembic import op

revision = "0014_personal_recipes"
down_revision = "0013_manual_meal_plan"
branch_labels = None
depends_on = None


def upgrade() -> None:
    if sa.inspect(op.get_bind()).has_table("personal_recipes"):
        return
    op.create_table(
        "personal_recipes",
        sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), primary_key=True),
        sa.Column("recipe_id", sa.String(128), primary_key=True),
        sa.Column("recipe_snapshot", sa.JSON(), nullable=False),
    )


def downgrade() -> None:
    op.drop_table("personal_recipes")
