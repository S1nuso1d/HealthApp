"""Add non-destructive interaction settings to personal feed posts."""

import sqlalchemy as sa
from alembic import op


revision = "0011_feed_interaction_policy"
down_revision = "7217297a4e06"
branch_labels = None
depends_on = None


def upgrade() -> None:
    # The historical bootstrap uses current ORM metadata for a fresh database.
    columns = {column["name"] for column in sa.inspect(op.get_bind()).get_columns("feed_posts")}
    if "comments_enabled" not in columns:
        op.add_column(
            "feed_posts",
            sa.Column("comments_enabled", sa.Boolean(), server_default=sa.true(), nullable=False),
        )
    if "allowed_reactions" not in columns:
        op.add_column(
            "feed_posts",
            sa.Column("allowed_reactions", sa.JSON(none_as_null=True), nullable=True),
        )


def downgrade() -> None:
    op.drop_column("feed_posts", "allowed_reactions")
    op.drop_column("feed_posts", "comments_enabled")
