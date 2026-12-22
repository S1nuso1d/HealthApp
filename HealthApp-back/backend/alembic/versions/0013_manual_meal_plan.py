"""Store HealthApp-owned manual meal-plan slots."""

import sqlalchemy as sa
from alembic import op

revision = "0013_manual_meal_plan"
down_revision = "0012_meal_questionnaire"
branch_labels = None
depends_on = None


def upgrade() -> None:
    if sa.inspect(op.get_bind()).has_table("meal_plan_entries"):
        return
    op.create_table(
        "meal_plan_entries",
        sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), primary_key=True),
        sa.Column("date", sa.Date(), primary_key=True),
        sa.Column("slot", sa.String(16), primary_key=True),
        sa.Column("recipe_snapshot", sa.JSON(), nullable=False),
        sa.CheckConstraint("slot IN ('breakfast','snack_1','lunch','snack_2','dinner')", name="ck_meal_plan_slot"),
    )


def downgrade() -> None:
    op.drop_table("meal_plan_entries")
