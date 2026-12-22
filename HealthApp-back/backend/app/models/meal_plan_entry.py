from sqlalchemy import JSON, CheckConstraint, Column, Date, ForeignKey, Integer, String

from app.db.database import Base


class MealPlanEntry(Base):
    __tablename__ = "meal_plan_entries"
    __table_args__ = (
        CheckConstraint("slot IN ('breakfast','snack_1','lunch','snack_2','dinner')", name="ck_meal_plan_slot"),
    )

    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), primary_key=True)
    date = Column(Date, primary_key=True)
    slot = Column(String(16), primary_key=True)
    recipe_snapshot = Column(JSON, nullable=False)
