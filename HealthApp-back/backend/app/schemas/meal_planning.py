from datetime import date
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field

from app.schemas.meal_preferences import MealSlot

Source = Literal["local", "receptoria"]
RecipeMealCategory = Literal["breakfast", "lunch", "dinner", "snack"]


class Ingredient(BaseModel):
    name: str
    amount: float | None = None
    unit: str | None = None


class Step(BaseModel):
    text: str
    timer_seconds: int | None = Field(default=None, gt=0, le=24 * 3600)


class Recipe(BaseModel):
    recipe_id: str
    version: str
    title: str
    servings: float
    ingredients: list[Ingredient]
    steps: list[Step]
    video_url: str | None = None
    source: Source
    cuisine: str | None = None
    skill: str | None = None
    equipment: tuple[str, ...] = ()
    cooking_minutes: int | None = None
    diet_styles: tuple[str, ...] = ()
    ingredient_flags: tuple[str, ...] = ()
    matches_preferences: bool | None = None
    description: str | None = Field(default=None, min_length=1, max_length=400)
    meal_categories: tuple[RecipeMealCategory, ...] = ()
    image_key: str | None = Field(default=None, pattern=r"^[a-z0-9_-]{1,64}$")


class RecipeCatalog(BaseModel):
    items: list[Recipe]
    allergen_notice: str = "Состав указан для справки и не подтверждает отсутствие аллергенов или следов."


class DaySlot(BaseModel):
    model_config = ConfigDict(extra="forbid")
    week_start: date
    date: date
    slot: MealSlot


class SlotPut(DaySlot):
    recipe_id: str = Field(pattern=r"^[A-Za-z0-9_-]{1,128}$")
    servings: float = Field(strict=True, gt=0, le=20, allow_inf_nan=False)
    source: Source
    version: str = Field(min_length=1, max_length=128)


class SlotEntry(BaseModel):
    date: date
    slot: MealSlot
    recipe: Recipe


class GroceryItem(BaseModel):
    name: str
    amount: float | None
    unit: str | None
    complete: bool


class WeekPlan(BaseModel):
    week_start: date
    entries: list[SlotEntry]
    grocery_list: list[GroceryItem]
