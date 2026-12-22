"""Community roles, join requests, moderation and audit lifecycle."""

from __future__ import annotations

import json
from typing import Sequence, Union

import sqlalchemy as sa
from alembic import op


revision: str = "0007_community_lifecycle"
down_revision: Union[str, None] = "0006_community_controls"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    bind = op.get_bind()
    inspector = sa.inspect(bind)
    club_columns = {column["name"] for column in inspector.get_columns("clubs")}
    missing_club_columns = []
    if "owner_id" not in club_columns:
        missing_club_columns.append(
            sa.Column(
                "owner_id",
                sa.Integer(),
                sa.ForeignKey("users.id", name="fk_clubs_owner_id_users"),
                nullable=True,
            )
        )
    if "posting_policy" not in club_columns:
        missing_club_columns.append(
            sa.Column("posting_policy", sa.String(length=24), nullable=False, server_default="all_members")
        )
    if missing_club_columns:
        if bind.dialect.name == "sqlite":
            with op.batch_alter_table("clubs", recreate="always") as batch_op:
                for column in missing_club_columns:
                    batch_op.add_column(column)
        else:
            for column in missing_club_columns:
                op.add_column("clubs", column)

    # creator_id is retained as nullable provenance. Ownership is represented
    # by owner_id and the owner membership; keeping this FK nullable lets a
    # transferred club survive deletion of its original creator.
    if "creator_id" in club_columns:
        if bind.dialect.name == "sqlite":
            with op.batch_alter_table("clubs", recreate="always") as batch_op:
                batch_op.alter_column(
                    "creator_id",
                    existing_type=sa.Integer(),
                    nullable=True,
                )
        else:
            op.alter_column(
                "clubs",
                "creator_id",
                existing_type=sa.Integer(),
                nullable=True,
            )

    table_names = set(inspector.get_table_names())
    if "club_join_requests" not in table_names:
        op.create_table(
            "club_join_requests",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column("club_id", sa.Integer(), sa.ForeignKey("clubs.id", ondelete="CASCADE"), nullable=False),
            sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
            sa.Column("status", sa.String(length=16), nullable=False, server_default="pending"),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
            sa.Column("updated_at", sa.DateTime(timezone=True), nullable=True),
            sa.Column("reviewed_by", sa.Integer(), sa.ForeignKey("users.id", ondelete="SET NULL"), nullable=True),
            sa.Column("reviewed_at", sa.DateTime(timezone=True), nullable=True),
            sa.UniqueConstraint("club_id", "user_id", name="uq_club_join_request_user"),
        )
        op.create_index("ix_club_join_requests_club_id", "club_join_requests", ["club_id"])
        op.create_index("ix_club_join_requests_user_id", "club_join_requests", ["user_id"])

    if "club_restrictions" not in table_names:
        op.create_table(
            "club_restrictions",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column("club_id", sa.Integer(), sa.ForeignKey("clubs.id", ondelete="CASCADE"), nullable=False),
            sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
            sa.Column("restriction_type", sa.String(length=16), nullable=False),
            sa.Column("reason", sa.String(length=500), nullable=False),
            sa.Column("starts_at", sa.DateTime(timezone=True), nullable=False, server_default=sa.func.now()),
            sa.Column("ends_at", sa.DateTime(timezone=True), nullable=True),
            sa.Column("actor_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="SET NULL"), nullable=True),
            sa.Column("revoked_at", sa.DateTime(timezone=True), nullable=True),
            sa.Column("revoked_by", sa.Integer(), sa.ForeignKey("users.id", ondelete="SET NULL"), nullable=True),
            sa.Column("is_active", sa.Boolean(), nullable=False, server_default=sa.true()),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
        )
        op.create_index("ix_club_restrictions_club_id", "club_restrictions", ["club_id"])
        op.create_index("ix_club_restrictions_user_id", "club_restrictions", ["user_id"])

    if "club_reports" not in table_names:
        op.create_table(
            "club_reports",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column("club_id", sa.Integer(), sa.ForeignKey("clubs.id", ondelete="CASCADE"), nullable=False),
            sa.Column("reporter_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
            sa.Column("target_type", sa.String(length=16), nullable=False),
            sa.Column("target_id", sa.Integer(), nullable=False),
            sa.Column("reason", sa.String(length=128), nullable=False),
            sa.Column("description", sa.String(length=1000), nullable=True),
            sa.Column("status", sa.String(length=16), nullable=False, server_default="open"),
            sa.Column("reviewer_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="SET NULL"), nullable=True),
            sa.Column("review_note", sa.String(length=1000), nullable=True),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
            sa.Column("updated_at", sa.DateTime(timezone=True), nullable=True),
        )
        op.create_index("ix_club_reports_club_id", "club_reports", ["club_id"])
        op.create_index("ix_club_reports_reporter_id", "club_reports", ["reporter_id"])

    if "club_audit_logs" not in table_names:
        op.create_table(
            "club_audit_logs",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column("club_id", sa.Integer(), sa.ForeignKey("clubs.id", ondelete="CASCADE"), nullable=False),
            sa.Column("actor_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="SET NULL"), nullable=True),
            sa.Column("action", sa.String(length=48), nullable=False),
            sa.Column("target_type", sa.String(length=16), nullable=True),
            sa.Column("target_id", sa.Integer(), nullable=True),
            sa.Column("reason", sa.String(length=500), nullable=True),
            sa.Column("starts_at", sa.DateTime(timezone=True), nullable=True),
            sa.Column("ends_at", sa.DateTime(timezone=True), nullable=True),
            sa.Column("metadata_json", sa.Text(), nullable=True),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
        )
        op.create_index("ix_club_audit_logs_club_id", "club_audit_logs", ["club_id"])
        op.create_index("ix_club_audit_logs_actor_id", "club_audit_logs", ["actor_id"])

    inspector = sa.inspect(bind)
    if "club_restrictions" in inspector.get_table_names():
        restriction_columns = {column["name"] for column in inspector.get_columns("club_restrictions")}
        if "is_active" not in restriction_columns:
            op.add_column(
                "club_restrictions",
                sa.Column("is_active", sa.Boolean(), nullable=False, server_default=sa.true()),
            )
        active_true = "true" if bind.dialect.name == "postgresql" else "1"
        active_false = "false" if bind.dialect.name == "postgresql" else "0"
        bind.execute(
            sa.text(
                "UPDATE club_restrictions SET is_active = "
                "CASE WHEN revoked_at IS NULL AND (ends_at IS NULL OR ends_at > CURRENT_TIMESTAMP) "
                f"THEN {active_true} ELSE {active_false} END"
            )
        )
        active_rows = bind.execute(
            sa.text(
                "SELECT id, club_id, user_id, restriction_type FROM club_restrictions "
                f"WHERE is_active = {active_true} ORDER BY created_at DESC, id DESC"
            )
        ).fetchall()
        seen_restrictions: set[tuple[int, int, str]] = set()
        for row_id, club_id, user_id, restriction_type in active_rows:
            key = (club_id, user_id, restriction_type)
            if key in seen_restrictions:
                bind.execute(
                    sa.text("UPDATE club_restrictions SET is_active = 0 WHERE id = :id"),
                    {"id": row_id},
                )
            else:
                seen_restrictions.add(key)

    inspector = sa.inspect(bind)
    if "club_poll_votes" not in inspector.get_table_names():
        op.create_table(
            "club_poll_votes",
            sa.Column("id", sa.Integer(), primary_key=True),
            sa.Column("post_id", sa.Integer(), sa.ForeignKey("club_posts.id", ondelete="CASCADE"), nullable=False),
            sa.Column("user_id", sa.Integer(), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
            sa.Column("option", sa.String(length=256), nullable=False),
            sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now()),
            sa.Column("updated_at", sa.DateTime(timezone=True), nullable=True),
            sa.UniqueConstraint("post_id", "user_id", name="uq_club_poll_vote_user"),
        )
        op.create_index("ix_club_poll_votes_post_id", "club_poll_votes", ["post_id"])
        op.create_index("ix_club_poll_votes_user_id", "club_poll_votes", ["user_id"])
        op.create_index("ix_club_poll_votes_post_option", "club_poll_votes", ["post_id", "option"])

    # Backfill normalized votes from the legacy JSON column once. Invalid or
    # out-of-scope legacy entries are ignored rather than making migration fail.
    poll_rows = bind.execute(
        sa.text("SELECT id, poll_votes FROM club_posts WHERE post_type = 'poll' AND poll_votes IS NOT NULL")
    ).fetchall()
    for post_id, raw_votes in poll_rows:
        try:
            votes = json.loads(raw_votes or "{}")
        except (TypeError, json.JSONDecodeError):
            continue
        if not isinstance(votes, dict):
            continue
        for option, voters in votes.items():
            if not isinstance(option, str) or not isinstance(voters, list):
                continue
            for user_id in voters:
                if not isinstance(user_id, int):
                    continue
                bind.execute(
                    sa.text(
                        "INSERT INTO club_poll_votes (post_id, user_id, option) "
                        "SELECT :post_id, :user_id, :option "
                        "WHERE NOT EXISTS (SELECT 1 FROM club_poll_votes "
                        "WHERE post_id = :post_id AND user_id = :user_id)"
                    ),
                    {"post_id": post_id, "user_id": user_id, "option": option[:256]},
                )

    # creator_id is the only existing ownership signal. Preserve all members and
    # promote only the creator; never guess an owner from insertion order.
    clubs = bind.execute(sa.text("SELECT id, creator_id FROM clubs")).fetchall()
    for club_id, creator_id in clubs:
        bind.execute(
            sa.text("UPDATE clubs SET owner_id = :owner_id WHERE id = :club_id AND owner_id IS NULL"),
            {"owner_id": creator_id, "club_id": club_id},
        )
        existing = bind.execute(
            sa.text("SELECT id FROM club_members WHERE club_id = :club_id AND user_id = :user_id"),
            {"club_id": club_id, "user_id": creator_id},
        ).first()
        if existing:
            bind.execute(
                sa.text("UPDATE club_members SET role = 'owner' WHERE club_id = :club_id AND user_id = :user_id"),
                {"club_id": club_id, "user_id": creator_id},
            )
        else:
            bind.execute(
                sa.text(
                    "INSERT INTO club_members (club_id, user_id, role) "
                    "VALUES (:club_id, :user_id, 'owner')"
                ),
                {"club_id": club_id, "user_id": creator_id},
            )

    # The database must contain at most one owner membership per community.
    # Normalize legacy duplicate owner rows before creating the invariant.
    for club_id, creator_id in clubs:
        owner_id = bind.execute(
            sa.text("SELECT owner_id FROM clubs WHERE id = :club_id"),
            {"club_id": club_id},
        ).scalar()
        owner_id = owner_id or creator_id
        bind.execute(
            sa.text(
                "UPDATE club_members SET role = 'admin' "
                "WHERE club_id = :club_id AND role = 'owner' AND user_id <> :owner_id"
            ),
            {"club_id": club_id, "owner_id": owner_id},
        )

    inspector = sa.inspect(bind)
    if "uq_club_owner_member" not in {idx["name"] for idx in inspector.get_indexes("club_members")}:
        op.create_index(
            "uq_club_owner_member",
            "club_members",
            ["club_id"],
            unique=True,
            sqlite_where=sa.text("role = 'owner'"),
            postgresql_where=sa.text("role = 'owner'"),
        )
    inspector = sa.inspect(bind)
    if "uq_club_active_restriction" not in {idx["name"] for idx in inspector.get_indexes("club_restrictions")}:
        op.create_index(
            "uq_club_active_restriction",
            "club_restrictions",
            ["club_id", "user_id", "restriction_type"],
            unique=True,
            sqlite_where=sa.text("is_active = 1"),
            postgresql_where=sa.text("is_active = true"),
        )
def downgrade() -> None:
    bind = op.get_bind()
    inspector = sa.inspect(bind)
    tables = set(inspector.get_table_names())
    for table_name, index_names in (
        ("club_audit_logs", ["ix_club_audit_logs_actor_id", "ix_club_audit_logs_club_id"]),
        ("club_reports", ["ix_club_reports_reporter_id", "ix_club_reports_club_id"]),
        ("club_restrictions", ["uq_club_active_restriction", "ix_club_restrictions_user_id", "ix_club_restrictions_club_id"]),
        ("club_join_requests", ["ix_club_join_requests_user_id", "ix_club_join_requests_club_id"]),
        ("club_poll_votes", ["ix_club_poll_votes_post_option", "ix_club_poll_votes_user_id", "ix_club_poll_votes_post_id"]),
    ):
        if table_name not in tables:
            continue
        existing_indexes = {idx["name"] for idx in inspector.get_indexes(table_name)}
        for index_name in index_names:
            if index_name in existing_indexes:
                op.drop_index(index_name, table_name=table_name)
        op.drop_table(table_name)

    inspector = sa.inspect(bind)
    if "club_members" in inspector.get_table_names():
        existing_indexes = {idx["name"] for idx in inspector.get_indexes("club_members")}
        if "uq_club_owner_member" in existing_indexes:
            op.drop_index("uq_club_owner_member", table_name="club_members")
    inspector = sa.inspect(bind)
    if "clubs" in inspector.get_table_names():
        club_columns = {column["name"] for column in inspector.get_columns("clubs")}
        columns_to_drop = [
            name for name in ("posting_policy", "owner_id") if name in club_columns
        ]
        if columns_to_drop:
            # SQLite cannot drop a column participating in a foreign-key
            # definition with a direct ALTER TABLE. Batch mode recreates the
            # table and preserves the remaining columns and constraints.
            with op.batch_alter_table("clubs", recreate="always") as batch_op:
                for column_name in columns_to_drop:
                    batch_op.drop_column(column_name)
