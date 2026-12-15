from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field, field_validator


class SymptomEntryCreate(BaseModel):
    @field_validator("symptom")
    @classmethod
    def validate_symptom(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("Название симптома не может быть пустым")
        return value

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
    @field_validator("medication_name")
    @classmethod
    def validate_medication_name(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("Название лекарства не может быть пустым")
        return value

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



class SymptomEntryUpdate(BaseModel):
    symptom: str | None = Field(default=None, min_length=1, max_length=120)
    severity: int | None = Field(default=None, ge=1, le=10)
    occurred_at: datetime | None = None
    notes: str | None = Field(default=None, max_length=2000)

    @field_validator("symptom")
    @classmethod
    def validate_symptom(cls, value: str | None) -> str | None:
        if value is None:
            return None
        value = value.strip()
        if not value:
            raise ValueError("Название симптома не может быть пустым")
        return value
