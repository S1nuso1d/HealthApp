from sqlalchemy import Column, ForeignKey, Integer, String
from sqlalchemy.orm import relationship

from app.db.database import Base
from app.db.encrypted_type import EncryptedText


class IntegrationCredential(Base):
    """Токены сторонних API (например FatSecret OAuth 1.0), привязанные к пользователю."""

    __tablename__ = "integration_credentials"

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False, index=True)
    provider = Column(String, nullable=False, index=True)  # fatsecret
    # Шифруются в БД (см. app/core/crypto.py); старые открытые значения читаются и
    # перешифровываются миграцией 0002 / при следующей записи.
    access_token = Column(EncryptedText, nullable=False)
    access_secret = Column(EncryptedText, nullable=False)

    user = relationship("User")
