"""Time-limited, revocable doctor report shares and access audit.

Revision ID: 0008_doctor_report_shares
Revises: 0007_health_diary
"""

from __future__ import annotations

from typing import Sequence, Union

import sqlalchemy as sa
from alembic import op

revision: str = "0008_doctor_report_shares"
down_revision: Union[str, None] = "0007_health_diary"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "doctor_report_shares",
        sa.Column("id", sa.Integer(), primary_key=True),
        sa.Column(
            "user_id",
            sa.Integer(),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("token_hash", sa.String(length=64), nullable=False, unique=True),
        sa.Column("start_date", sa.Date(), nullable=False),
        sa.Column("end_date", sa.Date(), nullable=False),
        sa.Column("metrics", sa.Text(), nullable=False),
        sa.Column("expires_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("revoked_at", sa.DateTime(timezone=True), nullable=True),
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            server_default=sa.func.now(),
            nullable=False,
        ),
    )
    op.create_index(
        "ix_doctor_report_shares_token_hash",
        "doctor_report_shares",
        ["token_hash"],
        unique=True,
    )
    op.create_index(
        "ix_doctor_report_shares_owner",
        "doctor_report_shares",
        ["user_id", "created_at"],
    )
    op.create_index(
        "ix_doctor_report_shares_expiry",
        "doctor_report_shares",
        ["expires_at"],
    )

    op.create_table(
        "doctor_report_share_accesses",
        sa.Column("id", sa.Integer(), primary_key=True),
        sa.Column(
            "share_id",
            sa.Integer(),
            sa.ForeignKey("doctor_report_shares.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("outcome", sa.String(length=16), nullable=False),
        sa.Column("client_ip", sa.String(length=45), nullable=True),
        sa.Column("user_agent", sa.String(length=255), nullable=True),
        sa.Column(
            "accessed_at",
            sa.DateTime(timezone=True),
            server_default=sa.func.now(),
            nullable=False,
        ),
    )
    op.create_index(
        "ix_doctor_report_share_accesses_share_time",
        "doctor_report_share_accesses",
        ["share_id", "accessed_at"],
    )


def downgrade() -> None:
    op.drop_index(
        "ix_doctor_report_share_accesses_share_time",
        table_name="doctor_report_share_accesses",
    )
    op.drop_table("doctor_report_share_accesses")
    op.drop_index("ix_doctor_report_shares_expiry", table_name="doctor_report_shares")
    op.drop_index("ix_doctor_report_shares_owner", table_name="doctor_report_shares")
    op.drop_index("ix_doctor_report_shares_token_hash", table_name="doctor_report_shares")
    op.drop_table("doctor_report_shares")
