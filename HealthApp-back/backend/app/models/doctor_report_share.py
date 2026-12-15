from sqlalchemy import Column, Date, DateTime, ForeignKey, Index, Integer, String, Text
from sqlalchemy.sql import func

from app.db.database import Base


class DoctorReportShare(Base):
    """Revocable, time-limited, read-only access to a selected doctor report."""

    __tablename__ = "doctor_report_shares"
    __table_args__ = (
        Index("ix_doctor_report_shares_owner", "user_id", "created_at"),
        Index("ix_doctor_report_shares_expiry", "expires_at"),
    )

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    token_hash = Column(String(64), nullable=False, unique=True, index=True)
    start_date = Column(Date, nullable=False)
    end_date = Column(Date, nullable=False)
    metrics = Column(Text, nullable=False)
    expires_at = Column(DateTime(timezone=True), nullable=False)
    revoked_at = Column(DateTime(timezone=True), nullable=True)
    created_at = Column(DateTime(timezone=True), server_default=func.now(), nullable=False)


class DoctorReportShareAccess(Base):
    """Audit record for attempts to open a known shared report link."""

    __tablename__ = "doctor_report_share_accesses"
    __table_args__ = (
        Index("ix_doctor_report_share_accesses_share_time", "share_id", "accessed_at"),
    )

    id = Column(Integer, primary_key=True, index=True)
    share_id = Column(
        Integer,
        ForeignKey("doctor_report_shares.id", ondelete="CASCADE"),
        nullable=False,
    )
    outcome = Column(String(16), nullable=False)  # allowed | expired | revoked
    client_ip = Column(String(45), nullable=True)
    user_agent = Column(String(255), nullable=True)
    accessed_at = Column(DateTime(timezone=True), server_default=func.now(), nullable=False)
