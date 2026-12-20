from sqlalchemy import Boolean, Column, ForeignKey, Integer, String, UniqueConstraint

from app.db.database import Base


class HealthConnectRecord(Base):
    __tablename__ = "health_connect_records"
    __table_args__ = (
        UniqueConstraint("user_id", "source_type", "source_provider", "record_type",
                         "external_id", name="uq_health_connect_owner_record"),
    )

    id = Column(Integer, primary_key=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    source_type = Column(String(32), nullable=False)
    source_provider = Column(String(32), nullable=False)
    record_type = Column(String(128), nullable=False)
    external_id = Column(String(512), nullable=False)
    source_application = Column(String(255))
    entity_type = Column(String(32), nullable=False)
    # Fixed-width UTC with nine fractional digits preserves Android Instant ordering.
    modified_at = Column(String(30), nullable=False)
    deleted = Column(Boolean, nullable=False)
