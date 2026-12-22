"""Store the owner's shopping basket separately from the weekly plan and diary."""

import sqlalchemy as sa
from alembic import op


revision = "0015_shopping_basket"
down_revision = "0014_personal_recipes"
branch_labels = None
depends_on = None


def upgrade() -> None:
    # Historical bootstrap creates tables from current ORM metadata.
    if not sa.inspect(op.get_bind()).has_table("shopping_basket_items"):
        op.create_table(
            "shopping_basket_items",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
            sa.Column("name", sa.String(200), nullable=False),
            sa.Column("amount", sa.Float(), nullable=True),
            sa.Column("unit", sa.String(40), nullable=True),
            sa.Column("plan_key", sa.String(64), nullable=True),
            sa.UniqueConstraint("user_id", "plan_key", name="uq_shopping_basket_plan_key"),
            sqlite_autoincrement=True,
        )


def downgrade() -> None:
    op.drop_table("shopping_basket_items")
