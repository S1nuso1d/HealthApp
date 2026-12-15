from datetime import date, datetime

from pydantic import BaseModel, Field


class DoctorReportShareCreate(BaseModel):
    start_date: date
    end_date: date
    metrics: list[str] = Field(min_length=1, max_length=8)
    expires_in_hours: int = Field(default=24, ge=1, le=168)


class DoctorReportShareCreated(BaseModel):
    id: int
    share_url: str
    start_date: date
    end_date: date
    metrics: list[str]
    expires_at: datetime


class DoctorReportShareOut(BaseModel):
    id: int
    start_date: date
    end_date: date
    metrics: list[str]
    created_at: datetime
    expires_at: datetime
    revoked_at: datetime | None
    is_active: bool
    is_active: bool
