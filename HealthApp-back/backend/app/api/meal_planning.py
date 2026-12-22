"""Manual recipe planning is separate from the food diary and from Receptoria writes."""

from datetime import date, datetime, timedelta, timezone
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError
from math import fsum, isfinite
from unicodedata import normalize
from uuid import uuid4

from fastapi import APIRouter, Depends, File, HTTPException, Response, UploadFile
from pydantic import ValidationError
from sqlalchemy.exc import NoResultFound
from sqlalchemy.orm import Session

from app.api import receptoria
from app.api.deps import get_current_user
from app.api.recipe_parse import router as recipe_parse_router
from app.api.shopping_basket import router as shopping_basket_router
from app.core.config import settings
from app.db.database import get_db
from app.db.diary_lock import lock_diary_owner
from app.models.meal_plan_entry import MealPlanEntry
from app.models.personal_recipe import PersonalRecipe
from app.models.personal_recipe_photo import PersonalRecipePhoto
from app.models.meal_preferences import MealPreferences
from app.models.profile import UserProfile
from app.models.user import User
from app.schemas.meal_planning import (
    GroceryItem, Ingredient, PersonalRecipeCreate, Recipe, RecipeCatalog, RecipeMealCategory, SlotEntry, SlotPut, Step, WeekPlan,
)
from app.schemas.meal_preferences import MealPreferencesSnapshot, MealSlot
from app.services.local_recipe_catalog import BY_ID, CATALOG
from app.services.recipe_photo import InvalidRecipePhoto, MAX_UPLOAD_BYTES, normalized_recipe_photo
from app.services.meal_preference_match import known_ingredient_constraints_match

router = APIRouter(prefix="/meal-planning", tags=["Meal planning"])
router.include_router(recipe_parse_router)
router.include_router(shopping_basket_router)
FIRST_WEEK, LAST_WEEK = date(2000, 1, 3), date(2100, 12, 27)
SLOT_ORDER = {slot: index for index, slot in enumerate(("breakfast", "snack_1", "lunch", "snack_2", "dinner"))}
SKILL = {"beginner": 0, "basic": 1, "intermediate": 2, "advanced": 3}
CUISINE_ALIASES = {
    "home": {"home", "домашняя"}, "russian": {"russian", "русская"},
    "mediterranean": {"mediterranean", "средиземноморская"}, "italian": {"italian", "итальянская"},
    "asian": {"asian", "азиатская"}, "caucasian": {"caucasian", "кавказская"},
    "mexican": {"mexican", "мексиканская"}, "middle_eastern": {"middle_eastern", "ближневосточная"},
    "indian": {"indian", "индийская"}, "japanese": {"japanese", "японская"}, "european": {"european", "европейская"},
}


def _key(text: str) -> str:
    return " ".join(normalize("NFKC", text).casefold().split())


def _planning_today() -> date:
    try:
        zone = ZoneInfo(settings.APP_TIMEZONE)
    except ZoneInfoNotFoundError:
        zone = timezone.utc
    return datetime.now(zone).date()


def _week_end(start: date, day: date | None = None) -> date:
    if not FIRST_WEEK <= start <= LAST_WEEK or start.weekday() != 0:
        raise HTTPException(422, "Укажите понедельник в допустимом диапазоне дат.")
    end = start + timedelta(days=6)
    if day is not None and not start <= day <= end:
        raise HTTPException(422, "День должен входить в выбранную неделю.")
    return end


def _matches(recipe: Recipe, preferences: MealPreferencesSnapshot | None) -> bool | None:
    if preferences is None:
        return None
    if not known_ingredient_constraints_match(recipe, preferences):
        return False
    if preferences.diet_style not in recipe.diet_styles or not preferences.equipment:
        return False
    if recipe.skill is None or SKILL[recipe.skill] > SKILL[preferences.skill]:
        return False
    if set(recipe.equipment) != {"no_equipment"} and not set(recipe.equipment) <= set(preferences.equipment):
        return False
    maximum = preferences.max_cooking_minutes
    if maximum is not None and (recipe.cooking_minutes is None or recipe.cooking_minutes > maximum):
        return False
    cuisine_names = CUISINE_ALIASES.get(recipe.cuisine, set())
    if preferences.disliked_cuisines:
        known = set().union(*CUISINE_ALIASES.values())
        dislikes = {_key(value) for value in preferences.disliked_cuisines}
        if dislikes - known or cuisine_names & dislikes:
            return False
    likes = {_key(value) for value in preferences.liked_cuisines}
    return not likes or bool(cuisine_names & likes)


def _private_photo_revisions(db: Session, owner: int, recipe_ids: set[str]) -> dict[str, str]:
    if not recipe_ids:
        return {}
    rows = db.query(PersonalRecipePhoto.recipe_id, PersonalRecipePhoto.revision).filter_by(user_id=owner)
    return {recipe_id: revision for recipe_id, revision in rows.filter(PersonalRecipePhoto.recipe_id.in_(recipe_ids))}


def _with_photo(recipe: Recipe, revisions: dict[str, str]) -> Recipe:
    if recipe.source != "personal":
        return recipe
    return recipe.model_copy(update={"photo_revision": revisions.get(recipe.recipe_id)})


@router.get("/recipes", response_model=RecipeCatalog)
def recipes(
    category: RecipeMealCategory | None = None,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> RecipeCatalog:
    row = db.get(MealPreferences, user.id)
    preferences = None
    if row is not None:
        try:
            preferences = MealPreferencesSnapshot.model_validate(row.snapshot)
        except ValidationError:
            pass  # An unreadable preference set never endorses a recipe.
    profile = db.query(UserProfile).filter_by(user_id=user.id).first()
    legacy_allergy = bool(profile and (profile.has_allergies or (profile.allergies_text or "").strip()))
    legacy_vegetarian = bool(profile and profile.is_vegetarian)
    curated = [
        recipe.model_copy(update={"matches_preferences": (
            False if legacy_allergy or (legacy_vegetarian and "vegetarian" not in recipe.diet_styles)
            else _matches(recipe, preferences)
        )})
        for recipe in CATALOG if category is None or category in recipe.meal_categories
    ]
    rows = db.query(PersonalRecipe).filter_by(user_id=user.id).all()
    personal = sorted(
        (Recipe.model_validate(item.recipe_snapshot) for item in rows),
        key=lambda item: (_key(item.title), item.recipe_id),
    )
    personal = [item for item in personal if category is None or category in item.meal_categories]
    revisions = _private_photo_revisions(db, user.id, {item.recipe_id for item in personal})
    return RecipeCatalog(items=[*curated, *(_with_photo(item, revisions) for item in personal)])


@router.post("/recipes", response_model=Recipe, status_code=201)
def create_recipe(
    body: PersonalRecipeCreate, user: User = Depends(get_current_user), db: Session = Depends(get_db),
) -> Recipe:
    owner = user.id
    _lock_owner(db, owner)
    recipe = Recipe(
        recipe_id=f"personal_{uuid4().hex}", version="1", source="personal",
        title=body.title, description=body.description, servings=body.servings,
        meal_categories=tuple(body.meal_categories),
        ingredients=[Ingredient(**item.model_dump()) for item in body.ingredients],
        steps=[Step(**item.model_dump()) for item in body.steps],
    )
    db.add(PersonalRecipe(user_id=owner, recipe_id=recipe.recipe_id, recipe_snapshot=recipe.model_dump(mode="json")))
    db.commit()
    return recipe


@router.post("/recipes/{recipe_id}/photo", response_model=Recipe)
def upload_recipe_photo(
    recipe_id: str, file: UploadFile = File(...),
    user: User = Depends(get_current_user), db: Session = Depends(get_db),
) -> Recipe:
    owner = user.id
    key = (owner, recipe_id)
    if db.get(PersonalRecipe, key) is None:
        raise HTTPException(404, "Recipe not found.")
    data = file.file.read(MAX_UPLOAD_BYTES + 1)
    if len(data) > MAX_UPLOAD_BYTES:
        raise HTTPException(413, "Recipe photo exceeds 5 MiB.")
    try:
        jpeg = normalized_recipe_photo(data)
    except InvalidRecipePhoto:
        raise HTTPException(422, "Upload a valid JPEG, PNG or WebP photo.") from None
    _lock_owner(db, owner)
    recipe = db.get(PersonalRecipe, key, populate_existing=True)
    if recipe is None:
        raise HTTPException(404, "Recipe not found.")
    photo = db.get(PersonalRecipePhoto, key)
    if photo is None:
        photo = PersonalRecipePhoto(user_id=owner, recipe_id=recipe_id)
        db.add(photo)
    revision = uuid4().hex
    photo.revision = revision
    photo.jpeg = jpeg
    result = _with_photo(Recipe.model_validate(recipe.recipe_snapshot), {recipe_id: revision})
    db.commit()
    return result


@router.get("/recipes/{recipe_id}/photo", response_class=Response)
def read_recipe_photo(recipe_id: str, user: User = Depends(get_current_user), db: Session = Depends(get_db)) -> Response:
    photo = db.get(PersonalRecipePhoto, (user.id, recipe_id))
    if photo is None:
        raise HTTPException(404, "Recipe photo not found.")
    return Response(
        content=photo.jpeg, media_type="image/jpeg",
        headers={"Cache-Control": "private, no-store", "X-Content-Type-Options": "nosniff"},
    )


def _recipe_snapshot(db: Session, owner: int, body: SlotPut) -> Recipe:
    if body.source == "local":
        base = BY_ID.get(body.recipe_id)
        if base is None:
            raise HTTPException(404, "Рецепт не найден.")
    elif body.source == "personal":
        stored = db.get(PersonalRecipe, (owner, body.recipe_id))
        if stored is None:
            raise HTTPException(404, "Рецепт не найден.")
        base = Recipe.model_validate(stored.recipe_snapshot)
    else:
        external = receptoria._recipe(db, owner, body.recipe_id)
        if external.recipe_id != body.recipe_id:
            raise HTTPException(503, "Не удалось подтвердить рецепт.")
        if external.servings is None:
            raise HTTPException(422, "Неизвестны исходные порции. Рецепт нельзя пересчитать для плана.")
        base = Recipe(
            recipe_id=external.recipe_id, version=external.version, title=external.title,
            servings=external.servings, ingredients=[
                Ingredient(name=item.name, amount=item.amount, unit=item.unit) for item in external.ingredients
            ], steps=[Step(text=text) for text in external.steps], source="receptoria", video_url=getattr(external, "video_url", None),
        )
    if body.version != base.version:
        raise HTTPException(409, "Рецепт изменился. Откройте его заново.")
    ratio = body.servings / base.servings
    if not isfinite(ratio):
        raise HTTPException(422, "Не удалось пересчитать исходные порции.")
    ingredients = []
    for item in base.ingredients:
        amount = item.amount * ratio if item.amount is not None else None
        if amount is not None and (not isfinite(amount) or amount > 20_000_000 or (amount == 0 and item.amount > 0)):
            raise HTTPException(422, "Количество ингредиента выходит за допустимые пределы.")
        ingredients.append(item.model_copy(update={"amount": amount}))
    return base.model_copy(update={"servings": body.servings, "ingredients": ingredients})


def _grocery(entries: list[SlotEntry]) -> list[GroceryItem]:
    grouped: dict[tuple[str, str], list[Ingredient]] = {}
    for entry in entries:
        for ingredient in entry.recipe.ingredients:
            grouped.setdefault((_key(ingredient.name), _key(ingredient.unit or "")), []).append(ingredient)
    result = []
    for (_, unit), items in sorted(grouped.items()):
        complete = bool(unit) and all(ingredient.amount is not None for ingredient in items)
        result.append(GroceryItem(
            name=items[0].name.strip(), amount=fsum(item.amount for item in items) if complete else None,
            unit=(items[0].unit or "").strip() if unit else None, complete=complete,
        ))
    return result


def _read_week(db: Session, owner: int, start: date, end: date) -> WeekPlan:
    rows = db.query(MealPlanEntry).filter(
        MealPlanEntry.user_id == owner, MealPlanEntry.date.between(start, end),
    ).all()
    entries = [
        SlotEntry(date=row.date, slot=row.slot, recipe=Recipe.model_validate(row.recipe_snapshot))
        for row in sorted(rows, key=lambda row: (row.date, SLOT_ORDER[row.slot]))
    ]
    revisions = _private_photo_revisions(db, owner, {
        entry.recipe.recipe_id for entry in entries if entry.recipe.source == "personal"
    })
    for entry in entries:
        entry.recipe = _with_photo(entry.recipe, revisions)
    return WeekPlan(week_start=start, entries=entries, grocery_list=_grocery(entries))


def _lock_owner(db: Session, owner: int) -> None:
    try:
        lock_diary_owner(db, owner)
    except NoResultFound:
        raise HTTPException(401, "Сеанс больше недействителен.") from None


@router.get("/week", response_model=WeekPlan)
def get_week(week_start: date, user: User = Depends(get_current_user), db: Session = Depends(get_db)) -> WeekPlan:
    return _read_week(db, user.id, week_start, _week_end(week_start))


@router.put("/week/entries", response_model=WeekPlan)
def save_entry(body: SlotPut, user: User = Depends(get_current_user), db: Session = Depends(get_db)) -> WeekPlan:
    end = _week_end(body.week_start, body.date)
    owner = user.id
    key = (owner, body.date, body.slot)
    beyond_window = body.date > _planning_today() + timedelta(days=14)
    # Reject an out-of-range new slot before making an external recipe lookup.
    if beyond_window and db.get(MealPlanEntry, key) is None:
        raise HTTPException(422, "Добавлять новые записи можно не позднее чем через 14 дней.")
    snapshot = _recipe_snapshot(db, owner, body)
    _lock_owner(db, owner)
    entry = db.get(MealPlanEntry, key, populate_existing=beyond_window)
    if entry is None:
        if beyond_window:
            # The existing slot may have been removed while resolving the recipe.
            raise HTTPException(422, "Добавлять новые записи можно не позднее чем через 14 дней.")
        entry = MealPlanEntry(user_id=owner, date=body.date, slot=body.slot)
        db.add(entry)
    entry.recipe_snapshot = snapshot.model_dump(mode="json")
    db.commit()
    return _read_week(db, owner, body.week_start, end)


@router.delete("/week/entries", response_model=WeekPlan)
def remove_entry(week_start: date, date: date, slot: MealSlot, user: User = Depends(get_current_user),
                 db: Session = Depends(get_db)) -> WeekPlan:
    end = _week_end(week_start, date)
    owner = user.id
    _lock_owner(db, owner)
    entry = db.get(MealPlanEntry, (owner, date, slot))
    if entry is not None:
        db.delete(entry)
    db.commit()
    return _read_week(db, owner, week_start, end)
