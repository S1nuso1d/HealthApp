"""Add private photo bytes for owner-authored recipes."""

import sqlalchemy as sa
from alembic import op

revision = "0016_recipe_photos"
down_revision = "0015_shopping_basket"
branch_labels = None
depends_on = None


def upgrade() -> None:
    if sa.inspect(op.get_bind()).has_table("personal_recipe_photos"):
        return
    op.create_table(
        "personal_recipe_photos",
        sa.Column("user_id", sa.Integer(), primary_key=True),
        sa.Column("recipe_id", sa.String(128), primary_key=True),
        sa.Column("revision", sa.String(32), nullable=False),
        sa.Column("jpeg", sa.LargeBinary(), nullable=False),
        sa.ForeignKeyConstraint(
            ("user_id", "recipe_id"), ("personal_recipes.user_id", "personal_recipes.recipe_id"),
            ondelete="CASCADE",
        ),
    )


def downgrade() -> None:
    op.drop_table("personal_recipe_photos")
