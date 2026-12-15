from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field


class SymptomEntryCreate(BaseModel):
    symptom: str = Field(min_length=1, max_length=120)
    severity: int | None = Field(default=None, ge=1, le=10)
    occurred_at: datetime
    notes: str | None = Field(default=None, max_length=2000)


class SymptomEntryOut(SymptomEntryCreate):
    id: int
    user_id: int
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)


class MedicationIntakeCreate(BaseModel):
    medication_name: str = Field(min_length=1, max_length=120)
    dosage: str | None = Field(default=None, max_length=80)
    taken_at: datetime
    reminder_id: int | None = None
    notes: str | None = Field(default=None, max_length=2000)


class MedicationIntakeOut(MedicationIntakeCreate):
    id: int
    user_id: int
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)
