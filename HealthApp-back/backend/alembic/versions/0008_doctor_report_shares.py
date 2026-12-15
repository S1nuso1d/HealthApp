"""Time-limited, revocable doctor report shares and access audit.

Revision ID: 0008_doctor_report_shares
Revises: 0007_health_diary
"""

from __future__ import annotations

from typing import Sequence, Union

from alembic import op

revision: str = "0008_doctor_report_shares"
down_revision: Union[str, None] = "0007_health_diary"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    from app.models.doctor_report_share import DoctorReportShare, DoctorReportShareAccess

    bind = op.get_bind()
    # The bootstrap revision creates tables from current metadata. These later
    # revisions must therefore tolerate an already-present table and repair
    # any missing model indexes without recreating the table.
    for model in (DoctorReportShare, DoctorReportShareAccess):
        table = model.__table__
        table.create(bind, checkfirst=True)
        for index in table.indexes:
            index.create(bind, checkfirst=True)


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
