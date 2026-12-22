"""HealthApp-owned M04 boundary. No health data goes to Receptoria."""
from datetime import datetime
import json
from typing import Annotated
from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, Path, Query, Response
from pydantic import ValidationError
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.api.idempotency import IdempotencyGuard
from app.api.meal import create_meal
from app.core.config import settings
from app.db.database import get_db
from app.models.user import User
from app.schemas.meal import MealCreate, MealOut
from app.schemas.receptoria import RecipeImport, RecipeLinkStart, RecipeNutrition, RecipePage, RecipePageQuery, RecipePortion, RecipePreview, RecipeStatus, RecipeView
from app.services import receptoria_client

router = APIRouter(prefix="/integrations/receptoria", tags=["Receptoria"])
RecipeId = Annotated[str, Path(pattern=r"^[A-Za-z0-9_-]{1,128}$")]

@router.get("/status", response_model=RecipeStatus)
def get_status(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    if not settings.RECEPTORIA_ENABLED:
        return RecipeStatus(enabled=False, linked=False, import_enabled=False)
    ref = receptoria_client.account_ref(db, user.id)
    return RecipeStatus(enabled=True, linked=bool(ref and receptoria_client.status(ref)),
                        import_enabled=settings.RECEPTORIA_IMPORT_ENABLED)

@router.post("/link/start", response_model=RecipeLinkStart)
def begin_link(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    try:
        return RecipeLinkStart.model_validate(receptoria_client.start(receptoria_client.account_ref(db, user.id, create=True)))
    except ValidationError:
        raise HTTPException(503, "Не удалось начать привязку.") from None

@router.post("/link/revoke", response_model=RecipeStatus)
def revoke_link(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    ref = receptoria_client.account_ref(db, user.id)
    if ref:
        receptoria_client.revoke(ref)
    return RecipeStatus(enabled=settings.RECEPTORIA_ENABLED, linked=False,
                        import_enabled=settings.RECEPTORIA_ENABLED and settings.RECEPTORIA_IMPORT_ENABLED)

def _recipe(db: Session, user_id: int, recipe_id: str) -> RecipeView:
    if not settings.RECEPTORIA_ENABLED:
        raise HTTPException(503, "Связь с Receptoria пока недоступна.")
    ref = receptoria_client.account_ref(db, user_id)
    if ref is None:
        raise HTTPException(404, "Рецепт или связь недоступны.")
    return receptoria_client.recipe(ref, recipe_id)

@router.get("/recipes", response_model=RecipePage)
def list_recipes(
    query: Annotated[RecipePageQuery, Query()],
    response: Response,
    user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
) -> RecipePage:
    if not settings.RECEPTORIA_ENABLED:
        raise HTTPException(503, "Связь с Receptoria пока недоступна.")
    ref = receptoria_client.account_ref(db, user.id)
    if ref is None:
        raise HTTPException(404, "Книга рецептов недоступна.")
    page = receptoria_client.recipes(ref, query.limit, query.offset)
    if receptoria_client.account_ref(db, user.id) != ref:
        raise HTTPException(404, "Книга рецептов недоступна.")
    response.headers["Cache-Control"] = "no-store"
    return page


@router.get("/recipes/{recipe_id}", response_model=RecipeView)
def read_recipe(recipe_id: RecipeId, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return _recipe(db, user.id, recipe_id)

def _portion(recipe: RecipeView, body: RecipePortion) -> RecipePreview:
    if recipe.version != body.version:
        raise HTTPException(409, "Рецепт изменился. Откройте его заново.")
    if recipe.servings is None:
        raise HTTPException(422, "Неизвестно число порций исходного рецепта.")
    ratio = body.servings / recipe.servings
    ingredients = []
    for item in recipe.ingredients:
        # Keep incompatible/unknown units and unknown amounts as-is (null).
        ingredients.append({"name": item.name, "unit": item.unit,
                            "amount": round(item.amount * ratio, 4) if item.amount is not None else None})
    n = recipe.nutrition_per_serving
    try:
        nutrition = RecipeNutrition(source=n.source, estimated=n.estimated, **{
            k: round(getattr(n, k) * body.servings, 4) if getattr(n, k) is not None else None
            for k in ("calories", "protein_g", "fat_g", "carbs_g")
        }) if n is not None else None
        return RecipePreview(recipe_id=recipe.recipe_id, version=recipe.version, title=recipe.title,
                             servings=body.servings, ingredients=ingredients, nutrition=nutrition,
                             import_enabled=settings.RECEPTORIA_IMPORT_ENABLED and nutrition is not None and
                             all(getattr(nutrition, k) is not None for k in ("calories", "protein_g", "fat_g", "carbs_g")))
    except ValidationError:
        raise HTTPException(422, "Выбранная порция выходит за допустимые пределы.") from None

@router.post("/recipes/{recipe_id}/preview", response_model=RecipePreview)
def portion_preview(recipe_id: RecipeId, body: RecipePortion, user: User = Depends(get_current_user),
                    db: Session = Depends(get_db)):
    return _portion(_recipe(db, user.id, recipe_id), body)

@router.post("/recipes/{recipe_id}/import", response_model=MealOut)
def import_recipe(recipe_id: RecipeId, body: RecipeImport, background_tasks: BackgroundTasks,
                  user: User = Depends(get_current_user), db: Session = Depends(get_db),
                  idem: IdempotencyGuard = Depends(IdempotencyGuard)):
    if not settings.RECEPTORIA_ENABLED or not settings.RECEPTORIA_IMPORT_ENABLED:
        raise HTTPException(503, "Добавление из Receptoria пока выключено.")
    if not idem.key:
        raise HTTPException(422, "Необходимо подтверждение одной операции.")
    preview = _portion(_recipe(db, user.id, recipe_id), body)
    if not preview.import_enabled:
        raise HTTPException(422, "В рецепте не хватает данных КБЖУ. Добавление недоступно.")
    n = preview.nutrition
    snapshot = {"recipe_id": preview.recipe_id, "version": preview.version,
                "servings": preview.servings,
                "nutrition_source": n.source if n else None, "estimated": n.estimated if n else None}
    meal = MealCreate(name=preview.title, meal_type=body.meal_type, meal_time=body.meal_time,
                      source="receptoria", notes=json.dumps(snapshot, ensure_ascii=False),
                      **{k: getattr(n, k) if n is not None else None
                         for k in ("calories", "protein_g", "fat_g", "carbs_g")})
    # Existing route's atomic receipt/meal transaction, using the import route's scoped key.
    return create_meal(meal, background_tasks, db=db, current_user=user, idem=idem)
