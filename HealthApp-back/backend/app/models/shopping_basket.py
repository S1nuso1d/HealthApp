from sqlalchemy import Column, Float, ForeignKey, Integer, String, UniqueConstraint

from app.db.database import Base


class ShoppingBasketItem(Base):
    __tablename__ = "shopping_basket_items"
    __table_args__ = (
        UniqueConstraint("user_id", "plan_key", name="uq_shopping_basket_plan_key"),
        {"sqlite_autoincrement": True},
    )

    id = Column(Integer, primary_key=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    name = Column(String(200), nullable=False)
    amount = Column(Float, nullable=True)
    unit = Column(String(40), nullable=True)
    # NULL for manual entries; stable identity for an ingredient in a saved plan snapshot.
    plan_key = Column(String(64), nullable=True)
