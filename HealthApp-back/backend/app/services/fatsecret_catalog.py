"""Приведение ответа FatSecret `food.get` к формату каталога (значения на 100 г/мл)."""

from __future__ import annotations

from typing import Any


def _num(value: Any) -> float | None:
    try:
        number = float(value)
    except (TypeError, ValueError):
        return None
    return number if number >= 0 else None


def _servings(food: dict) -> list[dict]:
    raw = (food.get("servings") or {}).get("serving")
    if isinstance(raw, dict):
        return [raw]
    return [s for s in (raw or []) if isinstance(s, dict)]


def _pick_serving(servings: list[dict]) -> tuple[dict, float] | None:
    """Порция в граммах/миллилитрах; лучше всего «100 г», иначе пересчитываем по массе."""
    candidates: list[tuple[dict, float]] = []
    for s in servings:
        unit = str(s.get("metric_serving_unit", "")).lower()
        amount = _num(s.get("metric_serving_amount"))
        if unit in ("g", "ml") and amount and amount > 0:
            candidates.append((s, amount))
    if not candidates:
        return None
    for s, amount in candidates:
        if abs(amount - 100) < 0.5:
            return s, amount
    return candidates[0]


def parse_fatsecret_food(payload: dict, barcode: str | None = None) -> dict | None:
    """Нормализованный словарь продукта на 100 г или None, если пересчитать не из чего."""
    food = payload.get("food") if isinstance(payload, dict) else None
    if not isinstance(food, dict):
        return None
    picked = _pick_serving(_servings(food))
    if picked is None:
        return None
    serving, amount = picked
    factor = 100.0 / amount

    def per100(key: str) -> float | None:
        value = _num(serving.get(key))
        return round(value * factor, 1) if value is not None else None

    calories = per100("calories")
    protein = per100("protein")
    fat = per100("fat")
    carbs = per100("carbohydrate")
    name = str(food.get("food_name") or "").strip()
    if not name:
        return None
    return {
        "barcode": barcode,
        "name": name,
        "brand": (str(food.get("brand_name") or "").strip() or None),
        "calories_100g": calories,
        "protein_g_100g": protein,
        "fat_g_100g": fat,
        "carbs_g_100g": carbs,
        "off_image_url": None,
        "source": "fatsecret",
        "is_complete": calories is not None and any(v for v in (protein, fat, carbs)),
    }
