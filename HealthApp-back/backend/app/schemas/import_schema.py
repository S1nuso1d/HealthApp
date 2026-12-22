from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, SkipValidation

from app.schemas.activity import ActivityCreate
from app.schemas.health_sample import HealthSampleCreate
from app.schemas.hydration import HydrationCreate
from app.schemas.meal import MealCreate
from app.schemas.sleep import SleepCreate


MAX_IMPORT_ITEMS = 5000  # на каждый список; больше — отправляйте несколькими запросами


class ImportBatchRequest(BaseModel):
    hydration: list[HydrationCreate] = Field(default_factory=list, max_length=MAX_IMPORT_ITEMS)
    meals: list[MealCreate] = Field(default_factory=list, max_length=MAX_IMPORT_ITEMS)
    sleeps: list[SleepCreate] = Field(default_factory=list, max_length=MAX_IMPORT_ITEMS)
    activities: list[ActivityCreate] = Field(default_factory=list, max_length=MAX_IMPORT_ITEMS)
    health_samples: list[HealthSampleCreate] = Field(default_factory=list, max_length=MAX_IMPORT_ITEMS)


class ImportBatchResponse(BaseModel):
    hydration_created: int = 0
    meals_created: int = 0
    sleeps_created: int = 0
    activities_created: int = 0
    health_samples_created: int = 0
    errors: list[str] = Field(default_factory=list)


class CsvImportBody(BaseModel):
    text: str = Field(
        ...,
        max_length=2_000_000,
        description="Текст CSV: по строке на запись, поля через «;»",
    )


class HealthConnectChange(BaseModel):
    model_config = ConfigDict(extra="forbid")

    op: Literal["upsert", "delete"]
    source_type: Literal["health_connect"]
    source_provider: Literal["android"]
    source_application: str | None = Field(
        None, max_length=255, pattern=r"^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)*$"
    )
    record_type: str = Field(max_length=128, pattern=r"^([A-Z][a-zA-Z0-9]*Record|StepsDaily)$")
    external_id: str = Field(min_length=1, max_length=512, pattern=r"^\S+$")
    modified_at: str = Field(max_length=35)
    entity_type: Literal["activities", "sleeps", "health_samples", "meals"]
    data: dict | None = None


class HealthConnectBatchRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    expected_user_id: int = Field(strict=True, gt=0)
    # Invalid individual changes must not reject valid siblings.
    changes: list[SkipValidation[HealthConnectChange]] = Field(max_length=500)


class HealthConnectBatchResponse(ImportBatchResponse):
    applied: int = 0
    warnings: list[str] = Field(default_factory=list)
