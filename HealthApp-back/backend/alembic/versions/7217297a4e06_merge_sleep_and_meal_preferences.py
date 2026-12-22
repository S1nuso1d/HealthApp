"""Merge sleep-overlap and historical meal-preferences branches

Revision ID: 7217297a4e06
Revises: 0006_sleep_overlap, 0010_meal_preferences
Create Date: 2026-12-22 07:37:19.114354

"""
from __future__ import annotations

from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


# revision identifiers, used by Alembic.
revision: str = '7217297a4e06'
down_revision: Union[str, None] = ('0006_sleep_overlap', '0010_meal_preferences')
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    pass


def downgrade() -> None:
    pass
