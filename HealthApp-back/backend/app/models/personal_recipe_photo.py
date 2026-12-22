from sqlalchemy import ForeignKeyConstraint, Integer, LargeBinary, String
from sqlalchemy.orm import Mapped, mapped_column

from app.db.database import Base


class PersonalRecipePhoto(Base):
    __tablename__ = "personal_recipe_photos"
    __table_args__ = (
        ForeignKeyConstraint(
            ("user_id", "recipe_id"), ("personal_recipes.user_id", "personal_recipes.recipe_id"),
            ondelete="CASCADE",
        ),
    )

    user_id: Mapped[int] = mapped_column(Integer, primary_key=True)
    recipe_id: Mapped[str] = mapped_column(String(128), primary_key=True)
    revision: Mapped[str] = mapped_column(String(32), nullable=False)
    jpeg: Mapped[bytes] = mapped_column(LargeBinary, nullable=False)
