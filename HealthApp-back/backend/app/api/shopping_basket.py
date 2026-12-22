from hashlib import sha256
import json

from fastapi import APIRouter, Depends, HTTPException
from pydantic import ValidationError
from sqlalchemy.exc import NoResultFound
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.db.diary_lock import lock_diary_owner
from app.models.meal_plan_entry import MealPlanEntry
from app.models.shopping_basket import ShoppingBasketItem
from app.models.user import User
from app.schemas.meal_planning import Recipe
from app.schemas.shopping_basket import Basket, BasketFromPlan, BasketItem, BasketItemPut

router = APIRouter(prefix="/basket")
MAX_ITEMS = 500


def _lock_owner(db: Session, owner: int) -> None:
    try:
        lock_diary_owner(db, owner)
    except NoResultFound:
        raise HTTPException(401, "Сеанс больше недействителен.") from None


def _rows(db: Session, owner: int):
    return db.query(ShoppingBasketItem).filter(ShoppingBasketItem.user_id == owner)


def _basket(db: Session, owner: int) -> Basket:
    return Basket(items=[
        BasketItem(id=row.id, name=row.name, amount=row.amount, unit=row.unit, source="plan" if row.plan_key else "manual")
        for row in _rows(db, owner).order_by(ShoppingBasketItem.id)
    ])


def _item(db: Session, owner: int, item_id: int) -> ShoppingBasketItem:
    row = _rows(db, owner).filter(ShoppingBasketItem.id == item_id).one_or_none()
    if row is None:
        raise HTTPException(404, "Позиция не найдена.")
    return row


def _check_capacity(db: Session, owner: int, additions: int) -> None:
    if additions and _rows(db, owner).count() + additions > MAX_ITEMS:
        raise HTTPException(409, "Список покупок заполнен.")


@router.get("", response_model=Basket)
def get_basket(user: User = Depends(get_current_user), db: Session = Depends(get_db)) -> Basket:
    return _basket(db, user.id)


@router.post("/from-plan", response_model=Basket)
def add_from_plan(body: BasketFromPlan, user: User = Depends(get_current_user),
                  db: Session = Depends(get_db)) -> Basket:
    owner = user.id
    _lock_owner(db, owner)
    row = db.get(MealPlanEntry, (owner, body.date, body.slot))
    if row is None:
        raise HTTPException(404, "Запланированный рецепт не найден.")
    try:
        recipe = Recipe.model_validate(row.recipe_snapshot)
    except ValidationError:
        raise HTTPException(409, "Не удалось прочитать сохранённый рецепт.") from None
    if (
        body.recipe_id is not None and (body.recipe_id, body.recipe_version) != (recipe.recipe_id, recipe.version)
        or body.servings is not None and body.servings != recipe.servings
    ):
        raise HTTPException(409, "Запланированный рецепт изменился. Откройте его заново.")
    indexes = sorted(set(body.ingredient_indexes)) if body.ingredient_indexes is not None else range(len(recipe.ingredients))
    if not indexes or any(index >= len(recipe.ingredients) for index in indexes):
        raise HTTPException(422, "Проверьте выбранные ингредиенты.")
    try:
        candidates = [
            (index, BasketItemPut(
                name=recipe.ingredients[index].name,
                amount=recipe.ingredients[index].amount,
                unit=(recipe.ingredients[index].unit or "").strip() or None,
            ))
            for index in indexes
        ]
    except ValidationError:
        raise HTTPException(422, "В сохранённом рецепте есть некорректный ингредиент.") from None

    keyed_items = {}
    for index, item in candidates:
        identity = [body.date.isoformat(), body.slot, recipe.source, recipe.recipe_id, recipe.version,
                    recipe.servings, index, item.name, item.amount, item.unit]
        key = sha256(json.dumps(identity, separators=(",", ":"), ensure_ascii=False).encode()).hexdigest()
        keyed_items[key] = item
    existing = {key for (key,) in _rows(db, owner).with_entities(ShoppingBasketItem.plan_key)}
    additions = [(key, item) for key, item in keyed_items.items() if key not in existing]
    _check_capacity(db, owner, len(additions))
    db.add_all(ShoppingBasketItem(user_id=owner, plan_key=key, **item.model_dump()) for key, item in additions)
    db.commit()
    return _basket(db, owner)


@router.post("/items", response_model=Basket)
def add_item(body: BasketItemPut, user: User = Depends(get_current_user),
             db: Session = Depends(get_db)) -> Basket:
    owner = user.id
    _lock_owner(db, owner)
    _check_capacity(db, owner, 1)
    db.add(ShoppingBasketItem(user_id=owner, **body.model_dump()))
    db.commit()
    return _basket(db, owner)


@router.put("/items/{item_id}", response_model=Basket)
def update_item(item_id: int, body: BasketItemPut, user: User = Depends(get_current_user),
                db: Session = Depends(get_db)) -> Basket:
    owner = user.id
    _lock_owner(db, owner)
    row = _item(db, owner, item_id)
    row.name, row.amount, row.unit = body.name, body.amount, body.unit
    db.commit()
    return _basket(db, owner)


@router.delete("/items/{item_id}", response_model=Basket)
def delete_item(item_id: int, user: User = Depends(get_current_user),
                db: Session = Depends(get_db)) -> Basket:
    owner = user.id
    _lock_owner(db, owner)
    db.delete(_item(db, owner, item_id))
    db.commit()
    return _basket(db, owner)
