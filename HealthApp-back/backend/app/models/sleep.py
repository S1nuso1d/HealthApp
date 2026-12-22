from sqlalchemy import Column, DateTime, Float, ForeignKey, Index, Integer, String
from sqlalchemy.sql import func
from sqlalchemy.orm import relationship

from app.db.database import Base


class SleepRecord(Base):
    __tablename__ = "sleep_records"
    # Дашборд и аналитика всегда спрашивают «сон этого пользователя за период»
    __table_args__ = (
        Index("ix_sleep_records_user_sleep_end", "user_id", "sleep_end"),
        Index("ix_sleep_records_user_sleep_start", "user_id", "sleep_start"),
    )

    id = Column(Integer, primary_key=True, index=True)
    health_connect_id = Column(
        Integer, ForeignKey("health_connect_records.id", ondelete="SET NULL"), unique=True, index=True
    )
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)

    sleep_start = Column(DateTime(timezone=True), nullable=False)
    sleep_end = Column(DateTime(timezone=True), nullable=False)

    duration_hours = Column(Float, nullable=False)

    quality_score = Column(Float, nullable=True)
    deep_sleep_minutes = Column(Integer, nullable=True)
    rem_sleep_minutes = Column(Integer, nullable=True)
    awakenings_count = Column(Integer, nullable=True)

    sleep_latency_minutes = Column(Integer, nullable=True)
    awake_time_minutes = Column(Integer, nullable=True)
    time_in_bed_minutes = Column(Integer, nullable=True)
    sleep_efficiency = Column(Float, nullable=True)

    day_type = Column(String, nullable=True)  # workday / weekend

    notes = Column(String, nullable=True)
    source = Column(String, default="manual")

    created_at = Column(DateTime(timezone=True), server_default=func.now())

    user = relationship("User")
from sqlalchemy import event
from app.db.sleep_overlap import install_sleep_overlap


@event.listens_for(SleepRecord.__table__, "after_create")
def _install_sleep_overlap(target, connection, **kwargs):
    install_sleep_overlap(connection)
