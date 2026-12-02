from sqlalchemy import Column, DateTime, Integer, String

from app.db.database import Base


class PasswordResetCode(Base):
    """Код сброса пароля из письма. Хранится только хэш, пароль меняется лишь после ввода кода."""

    __tablename__ = "password_reset_codes"

    id = Column(Integer, primary_key=True, index=True)
    email = Column(String, unique=True, index=True, nullable=False)
    code_hash = Column(String(64), nullable=False)
    attempts = Column(Integer, nullable=False, default=0)
    expires_at = Column(DateTime(timezone=True), nullable=False)
    created_at = Column(DateTime(timezone=True), nullable=False)
