"""Сообщества и каналы: настройки, роли, публикации, реакции, комментарии, жалобы, журнал действий.

Revision ID: 0006_communities
Revises: 0005_idempotency_keys
"""

from __future__ import annotations

from typing import Sequence, Union

from alembic import op

revision: str = "0006_communities"
down_revision: Union[str, None] = "0005_idempotency_keys"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    from app.models.community import (
        Community, CommunityAuditLog, CommunityComment, CommunityMember, CommunityPost, CommunityReaction, CommunityReport,
    )

    bind = op.get_bind()
    # Порядок важен: сначала таблицы, на которые ссылаются внешние ключи
    for model in (Community, CommunityMember, CommunityPost, CommunityReaction, CommunityComment, CommunityReport, CommunityAuditLog):
        model.__table__.create(bind, checkfirst=True)


def downgrade() -> None:
    for table in ("community_audit_log", "community_reports", "community_comments", "community_reactions", "community_posts", "community_members", "communities"):
        op.drop_table(table)
