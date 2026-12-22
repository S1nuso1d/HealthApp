from datetime import date
from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, StrictInt, StringConstraints, model_validator

from app.schemas.meal_preferences import MealSlot


class BasketItemPut(BaseModel):
    model_config = ConfigDict(extra="forbid")

    name: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=200)]
    amount: Annotated[float, Field(strict=True, ge=0, le=20_000_000, allow_inf_nan=False)] | None = None
    unit: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=40)] | None = None


class BasketItem(BasketItemPut):
    id: int
    source: Literal["manual", "plan"]


class Basket(BaseModel):
    items: list[BasketItem]


class BasketFromPlan(BaseModel):
    model_config = ConfigDict(extra="forbid")

    date: date
    slot: MealSlot
    ingredient_indexes: list[Annotated[StrictInt, Field(ge=0)]] | None = Field(default=None, min_length=1, max_length=100)
    recipe_id: str | None = Field(default=None, min_length=1, max_length=128)
    recipe_version: str | None = Field(default=None, min_length=1, max_length=128)
    servings: Annotated[float, Field(strict=True, gt=0, le=20, allow_inf_nan=False)] | None = None

    @model_validator(mode="after")
    def consistent_reference(self):
        if (self.recipe_id is None) != (self.recipe_version is None):
            raise ValueError("recipe_id and recipe_version must be supplied together")
        return self
