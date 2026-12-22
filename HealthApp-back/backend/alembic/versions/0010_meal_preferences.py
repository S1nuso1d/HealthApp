"""Optional meal planning preferences."""
import sqlalchemy as sa
from alembic import op

revision = "0010_meal_preferences"
down_revision = "0009_diary_revisions"
branch_labels = None
depends_on = None

def upgrade() -> None:
    existing = {column["name"] for column in sa.inspect(op.get_bind()).get_columns("user_profiles")}
    with op.batch_alter_table("user_profiles") as batch:
        if "liked_foods" not in existing:
            batch.add_column(sa.Column("liked_foods", sa.String(500), nullable=True))
        if "disliked_foods" not in existing:
            batch.add_column(sa.Column("disliked_foods", sa.String(500), nullable=True))
        if "meal_budget" not in existing:
            batch.add_column(sa.Column("meal_budget", sa.String(100), nullable=True))
        if "cooking_minutes" not in existing:
            batch.add_column(sa.Column("cooking_minutes", sa.Integer, nullable=True))
        if "meals_per_day" not in existing:
            batch.add_column(sa.Column("meals_per_day", sa.Integer, nullable=True))

def downgrade() -> None:
    with op.batch_alter_table("user_profiles") as batch:
        batch.drop_column("meals_per_day")
        batch.drop_column("cooking_minutes")
        batch.drop_column("meal_budget")
        batch.drop_column("disliked_foods")
        batch.drop_column("liked_foods")
