from sqlalchemy import Column, Date, DateTime, ForeignKey, Integer, String, UniqueConstraint
from sqlalchemy.sql import func

from app.db.database import Base

# Допустимые пометки дня. Дни с пометкой исключаются из поиска закономерностей:
# болезнь, поездка и сильный стресс меняют сон и самочувствие сами по себе.
DAY_TAGS = ("ill", "travel", "stress")


class DayTag(Base):
    __tablename__ = "day_tags"
    __table_args__ = (UniqueConstraint("user_id", "day", name="uq_day_tags_user_day"),)

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    day = Column(Date, nullable=False)
    tag = Column(String(16), nullable=False)
    created_at = Column(DateTime(timezone=True), server_default=func.now())
