from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, StrictInt, StringConstraints, field_validator, model_validator


DietStyle = Literal["balanced", "low_carb", "keto", "mediterranean", "paleo", "vegetarian", "vegan"]
Restriction = Literal["halal", "kosher", "no_alcohol", "lactose_free"]
Skill = Literal["beginner", "basic", "intermediate", "advanced"]
Equipment = Literal["stove", "oven", "microwave", "air_fryer", "multicooker", "blender", "grill", "no_equipment"]
MealSlot = Literal["breakfast", "snack_1", "lunch", "snack_2", "dinner"]
Entry = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=64)]
Priority = Annotated[StrictInt, Field(ge=1, le=5)]


class MealPriorities(BaseModel):
    model_config = ConfigDict(extra="forbid")

    speed: Priority
    variety: Priority
    simplicity: Priority
    taste: Priority
    budget: Priority


class MealPreferencesSnapshot(BaseModel):
    model_config = ConfigDict(extra="forbid")

    diet_style: DietStyle
    restrictions: list[Restriction] = Field(max_length=4)
    allergies: list[Entry] = Field(max_length=20)
    excluded_foods: list[Entry] = Field(max_length=20)
    liked_cuisines: list[Entry] = Field(max_length=20)
    disliked_cuisines: list[Entry] = Field(max_length=20)
    skill: Skill
    equipment: list[Equipment] = Field(max_length=8)
    meal_slots: list[MealSlot] = Field(min_length=2, max_length=5)
    max_cooking_minutes: StrictInt | None = None
    priorities: MealPriorities

    @field_validator("max_cooking_minutes")
    @classmethod
    def allowed_cooking_time(cls, value: int | None) -> int | None:
        if value is not None and value not in (15, 30, 60):
            raise ValueError("must be 15, 30, 60, or null")
        return value

    @field_validator(
        "restrictions", "allergies", "excluded_foods", "liked_cuisines",
        "disliked_cuisines", "equipment", "meal_slots",
    )
    @classmethod
    def unique_entries(cls, values: list[str]) -> list[str]:
        if len(values) != len({value.casefold() for value in values}):
            raise ValueError("duplicate entries")
        return values

    @model_validator(mode="after")
    def consistent_choices(self):
        if "no_equipment" in self.equipment and len(self.equipment) > 1:
            raise ValueError("no_equipment cannot be combined with equipment")
        if {v.casefold() for v in self.liked_cuisines} & {v.casefold() for v in self.disliked_cuisines}:
            raise ValueError("liked and disliked cuisines cannot overlap")
        return self
