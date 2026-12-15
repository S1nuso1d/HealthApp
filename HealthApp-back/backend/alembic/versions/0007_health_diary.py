"""Symptom diary and confirmed medication intake records.

Revision ID: 0007_health_diary
Revises: 0006_communities
"""

from __future__ import annotations

from typing import Sequence, Union

from alembic import op

revision: str = "0007_health_diary"
down_revision: Union[str, None] = "0006_communities"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    from app.models.health_diary import MedicationIntake, SymptomEntry

    bind = op.get_bind()
    SymptomEntry.__table__.create(bind, checkfirst=True)
    MedicationIntake.__table__.create(bind, checkfirst=True)


def downgrade() -> None:
    op.drop_table("medication_intakes")
    op.drop_table("symptom_entries")
