from sqlalchemy import Column, DateTime, ForeignKey, Integer, String, Text, UniqueConstraint
from sqlalchemy.sql import func

from app.db.database import Base


class IdempotencyKey(Base):
    """Результат уже выполненной записи по ключу Idempotency-Key.

    Офлайн-очередь приложения повторяет запросы, если ответ потерялся. По ключу сервер
    возвращает прежний результат вместо создания второй записи.
    """

    __tablename__ = "idempotency_keys"
    __table_args__ = (UniqueConstraint("user_id", "key", "scope", name="uq_idempotency_user_key_scope"),)

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    key = Column(String(80), nullable=False)
    scope = Column(String(200), nullable=False)
    response_json = Column(Text, nullable=False)
    created_at = Column(DateTime(timezone=True), server_default=func.now(), index=True)
