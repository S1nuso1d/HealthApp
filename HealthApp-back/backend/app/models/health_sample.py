from sqlalchemy import Column, DateTime, Float, ForeignKey, Index, Integer, String, Text
from sqlalchemy.sql import func

from app.db.database import Base


class HealthSample(Base):
    """Универсальные выборки с часов/Health Connect (пульс, SpO₂, калории за интервал и т.д.)."""

    __tablename__ = "health_samples"
    __table_args__ = (
        Index("ix_health_samples_user_recorded_at", "user_id", "recorded_at"),
    )

    id = Column(Integer, primary_key=True, index=True)
    health_connect_id = Column(
        Integer, ForeignKey("health_connect_records.id", ondelete="SET NULL"), unique=True, index=True
    )
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)

    recorded_at = Column(DateTime(timezone=True), nullable=False, index=True)
    period_end = Column(DateTime(timezone=True), nullable=True)
    metric = Column(String(64), nullable=False, index=True)
    value1 = Column(Float, nullable=True)
    value2 = Column(Float, nullable=True)
    text_value = Column(Text, nullable=True)
    source = Column(String(64), nullable=False, default="health_connect")

    created_at = Column(DateTime(timezone=True), server_default=func.now(), index=True)
