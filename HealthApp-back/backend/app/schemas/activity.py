from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field


class ActivityCreate(BaseModel):
    activity_type: str
    start_time: datetime
    end_time: datetime

    duration_minutes: int = Field(ge=1, le=1440)

    steps: int | None = Field(default=None, ge=0, le=200000)
    distance_km: float | None = Field(default=None, ge=0, le=1000)
    calories_burned: float | None = Field(default=None, ge=0, le=20000)
    avg_heart_rate: int | None = Field(default=None, ge=20, le=260)
    avg_power_w: float | None = Field(default=None, ge=0, le=3000)
    avg_speed_m_s: float | None = Field(default=None, ge=0, le=100)

    intensity: str | None = None
    activity_category: str | None = None
    perceived_exertion: int | None = Field(default=None, ge=0, le=20)

    minutes_before_sleep: int | None = Field(default=None, ge=0, le=1440)
    is_evening_activity: bool | None = None

    notes: str | None = None
    source: str = "manual"


class ActivityOut(BaseModel):
    id: int
    user_id: int

    activity_type: str
    start_time: datetime
    end_time: datetime

    duration_minutes: int

    steps: int | None = None
    distance_km: float | None = None
    calories_burned: float | None = None
    avg_heart_rate: int | None = None
    avg_power_w: float | None = None
    avg_speed_m_s: float | None = None

    intensity: str | None = None
    activity_category: str | None = None
    perceived_exertion: int | None = None

    minutes_before_sleep: int | None = None
    is_evening_activity: bool | None = None

    notes: str | None = None
    source: str

    created_at: datetime | None = None

    model_config = ConfigDict(from_attributes=True)