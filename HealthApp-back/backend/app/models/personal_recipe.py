from sqlalchemy import ForeignKey, Integer, JSON, String
from sqlalchemy.orm import Mapped, mapped_column

from app.db.database import Base


class PersonalRecipe(Base):
    __tablename__ = "personal_recipes"

    user_id: Mapped[int] = mapped_column(Integer, ForeignKey("users.id", ondelete="CASCADE"), primary_key=True)
    recipe_id: Mapped[str] = mapped_column(String(128), primary_key=True)
    recipe_snapshot: Mapped[dict] = mapped_column(JSON, nullable=False)
