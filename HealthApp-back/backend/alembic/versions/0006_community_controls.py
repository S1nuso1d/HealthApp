"""Community visibility, moderation settings and post interactions.

Revision ID: 0006_community_controls
Revises: 0005_idempotency_keys
"""

from __future__ import annotations

from typing import Sequence, Union

import sqlalchemy as sa
from alembic import op


revision: str = "0006_community_controls"
down_revision: Union[str, None] = "0005_idempotency_keys"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    bind = op.get_bind()
    inspector = sa.inspect(bind)
    club_columns = {column["name"] for column in inspector.get_columns("clubs")}
    if "visibility" not in club_columns:
        op.add_column(
            "clubs",
            sa.Column("visibility", sa.String(length=16), nullable=False, server_default="public"),
        )
    if "comments_enabled" not in club_columns:
        op.add_column(
            "clubs",
            sa.Column("comments_enabled", sa.Boolean(), nullable=False, server_default=sa.true()),
        )
    if "allowed_reactions" not in club_columns:
        op.add_column(
            "clubs",
            sa.Column(
                "allowed_reactions",
                sa.Text(),
                nullable=False,
                server_default=sa.text("'[\"👍\", \"❤️\", \"🔥\"]'"),
            ),
        )

    if "club_post_reactions" not in inspector.get_table_names():
        op.create_table(
            "club_post_reactions",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column(
                "post_id",
                sa.Integer(),
                sa.ForeignKey("club_posts.id", ondelete="CASCADE"),
                nullable=False,
            ),
            sa.Column(
                "user_id",
                sa.Integer(),
                sa.ForeignKey("users.id", ondelete="CASCADE"),
                nullable=False,
            ),
            sa.Column("emoji", sa.String(length=16), nullable=False),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
            sa.UniqueConstraint("post_id", "user_id", name="uq_club_post_reaction_user"),
        )
        op.create_index("ix_club_post_reactions_post_id", "club_post_reactions", ["post_id"])
        op.create_index("ix_club_post_reactions_user_id", "club_post_reactions", ["user_id"])

    if "club_comments" not in inspector.get_table_names():
        op.create_table(
            "club_comments",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column(
                "post_id",
                sa.Integer(),
                sa.ForeignKey("club_posts.id", ondelete="CASCADE"),
                nullable=False,
            ),
            sa.Column(
                "user_id",
                sa.Integer(),
                sa.ForeignKey("users.id", ondelete="CASCADE"),
                nullable=False,
            ),
            sa.Column("text", sa.Text(), nullable=False),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
        )
        op.create_index("ix_club_comments_post_id", "club_comments", ["post_id"])
        op.create_index("ix_club_comments_user_id", "club_comments", ["user_id"])


def downgrade() -> None:
    op.drop_index("ix_club_comments_user_id", table_name="club_comments")
    op.drop_index("ix_club_comments_post_id", table_name="club_comments")
    op.drop_table("club_comments")
    op.drop_index("ix_club_post_reactions_user_id", table_name="club_post_reactions")
    op.drop_index("ix_club_post_reactions_post_id", table_name="club_post_reactions")
    op.drop_table("club_post_reactions")
    op.drop_column("clubs", "allowed_reactions")
    op.drop_column("clubs", "comments_enabled")
    op.drop_column("clubs", "visibility")
