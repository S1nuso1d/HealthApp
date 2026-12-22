from sqlalchemy import JSON, Column, ForeignKey, Integer

from app.db.database import Base


class MealPreferences(Base):
    __tablename__ = "meal_preferences"

    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), primary_key=True)
    snapshot = Column(JSON, nullable=False)
