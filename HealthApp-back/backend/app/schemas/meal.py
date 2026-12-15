from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field


class BarcodeFoodResponse(BaseModel):
    name: str
    calories: float | None = None
    protein_g: float | None = None
    fat_g: float | None = None
    carbs_g: float | None = None
    brand: str | None = None
    image_url: str | None = None

class MealCreate(BaseModel):
    meal_type: str
    name: str

    calories: float | None = Field(default=None, ge=0, le=20000)
    protein_g: float | None = Field(default=None, ge=0, le=2000)
    fat_g: float | None = Field(default=None, ge=0, le=2000)
    carbs_g: float | None = Field(default=None, ge=0, le=3000)
    fiber_g: float | None = Field(default=None, ge=0, le=500)
    sugar_g: float | None = Field(default=None, ge=0, le=2000)

    caffeine_mg: float | None = Field(default=None, ge=0, le=2000)
    water_ml: float | None = Field(default=None, ge=0, le=10000)
    portion_g: float | None = Field(default=None, ge=0, le=10000)

    glycemic_load: float | None = Field(default=None, ge=0, le=500)
    meal_category: str | None = None

    minutes_before_sleep: int | None = Field(default=None, ge=0, le=1440)
    is_late_meal: bool | None = None

    meal_time: datetime

    notes: str | None = None
    source: str = "manual"


class MealOut(BaseModel):
    id: int
    user_id: int

    meal_type: str
    name: str

    calories: float | None = None
    protein_g: float | None = None
    fat_g: float | None = None
    carbs_g: float | None = None
    fiber_g: float | None = None
    sugar_g: float | None = None

    caffeine_mg: float | None = None
    water_ml: float | None = None
    portion_g: float | None = None

    glycemic_load: float | None = None
    meal_category: str | None = None

    minutes_before_sleep: int | None = None
    is_late_meal: bool | None = None

    meal_time: datetime

    notes: str | None = None
    source: str

    created_at: datetime | None = None

    model_config = ConfigDict(from_attributes=True)