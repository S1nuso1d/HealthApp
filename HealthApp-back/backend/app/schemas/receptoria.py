"""M04 public projection: no owner IDs, credentials or inferred nutrition."""
from datetime import datetime
from typing import Literal
from pydantic import BaseModel, ConfigDict, Field

class RecipeIngredient(BaseModel):
    name: str = Field(min_length=1, max_length=400)
    amount: float | None = Field(default=None, ge=0, le=1000000, allow_inf_nan=False)
    unit: str | None = Field(default=None, max_length=64)

class RecipeNutrition(BaseModel):
    calories: float | None = Field(default=None, ge=0, le=20000, allow_inf_nan=False)
    protein_g: float | None = Field(default=None, ge=0, le=2000, allow_inf_nan=False)
    fat_g: float | None = Field(default=None, ge=0, le=2000, allow_inf_nan=False)
    carbs_g: float | None = Field(default=None, ge=0, le=3000, allow_inf_nan=False)
    source: str = Field(min_length=1, max_length=100)
    estimated: bool

class RecipeView(BaseModel):
    model_config = ConfigDict(extra="ignore")
    recipe_id: str = Field(pattern=r"^[A-Za-z0-9_-]{1,128}$")
    version: str = Field(min_length=1, max_length=128)
    title: str = Field(min_length=1, max_length=255)
    servings: float | None = Field(default=None, gt=0, le=10000, allow_inf_nan=False)
    ingredients: list[RecipeIngredient] = Field(max_length=300)
    steps: list[str] = Field(max_length=300)
    updated_at: datetime
    video_url: str | None = Field(default=None, pattern=r'^https://(?:www\.youtube\.com/watch\?v=[A-Za-z0-9_-]{11}|vkvideo\.ru/video-?[0-9]{1,20}_[0-9]{1,20})$')
    nutrition_per_serving: RecipeNutrition | None = None

class RecipeSummary(BaseModel):
    recipe_id: str = Field(pattern=r"^[A-Za-z0-9_-]{1,128}$")
    title: str = Field(min_length=1, max_length=255)
    servings: int | None = Field(default=None, gt=0, le=10000)
    time_minutes: int | None = Field(default=None, gt=0, le=100000)


class RecipePage(BaseModel):
    items: list[RecipeSummary] = Field(max_length=50)
    total: int = Field(ge=0, le=10000)
    limit: int = Field(ge=1, le=50)
    offset: int = Field(ge=0, le=10000)


class RecipePageQuery(BaseModel):
    model_config = ConfigDict(extra="forbid")
    limit: int = Field(default=20, ge=1, le=50)
    offset: int = Field(default=0, ge=0, le=10000)


class RecipeStatus(BaseModel):
    enabled: bool
    linked: bool
    import_enabled: bool

class RecipeLinkStart(BaseModel):
    telegram_url: str
    expires_at: datetime

class RecipePortion(BaseModel):
    version: str = Field(min_length=1, max_length=128)
    servings: float = Field(gt=0, le=20, allow_inf_nan=False)

class RecipeImport(RecipePortion):
    confirmed: Literal[True]
    meal_type: Literal["breakfast", "lunch", "dinner", "snack"]
    meal_time: datetime

class RecipePreview(BaseModel):
    recipe_id: str
    version: str
    title: str
    servings: float
    ingredients: list[RecipeIngredient]
    nutrition: RecipeNutrition | None = None
    import_enabled: bool
