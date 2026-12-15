from sqlalchemy import Column, DateTime, ForeignKey, Index, Integer, String, Text
from sqlalchemy.sql import func

from app.db.database import Base


class SymptomEntry(Base):
    """User-reported symptom occurrence; this is not a diagnosis."""

    __tablename__ = "symptom_entries"
    __table_args__ = (
        Index("ix_symptom_entries_user_occurred", "user_id", "occurred_at"),
    )

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    symptom = Column(String(120), nullable=False)
    severity = Column(Integer, nullable=True)
    occurred_at = Column(DateTime(timezone=True), nullable=False)
    notes = Column(Text, nullable=True)
    created_at = Column(DateTime(timezone=True), server_default=func.now(), nullable=False)


class MedicationIntake(Base):
    """A factual record that the user confirms a medication dose was taken."""

    __tablename__ = "medication_intakes"
    __table_args__ = (
        Index("ix_medication_intakes_user_taken", "user_id", "taken_at"),
    )

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    reminder_id = Column(
        Integer,
        ForeignKey("pill_reminders.id", ondelete="SET NULL"),
        nullable=True,
    )
    medication_name = Column(String(120), nullable=False)
    dosage = Column(String(80), nullable=True)
    taken_at = Column(DateTime(timezone=True), nullable=False)
    notes = Column(Text, nullable=True)
    created_at = Column(DateTime(timezone=True), server_default=func.now(), nullable=False)
