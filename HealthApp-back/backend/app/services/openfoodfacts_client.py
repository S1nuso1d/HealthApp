"""Клиент Open Food Facts (российский контур + world fallback)."""

from __future__ import annotations

import logging
import math
import time
from collections import OrderedDict, deque
from threading import Lock
from typing import Any

import httpx

from app.services import barcode_utils

logger = logging.getLogger(__name__)

USER_AGENT = "HealthApp/1.0 (nutrition; https://health-app.ru/)"
OFF_RU_PRODUCT_URL = "https://ru.openfoodfacts.org/api/v2/product/{code}"
OFF_WORLD_PRODUCT_URL = "https://world.openfoodfacts.org/api/v2/product/{code}"
OFF_RU_SEARCH_URL = "https://ru.openfoodfacts.org/cgi/search.pl"
OFF_WORLD_SEARCH_URL = "https://world.openfoodfacts.org/cgi/search.pl"
OFF_FIELDS = "product_name,product_name_ru,brands,nutriments,image_front_url,code,countries_tags,nutrition_data_per,product_quantity_unit"


class SearchResults(list):
    def __init__(self, items=(), *, status: str = "success"):
        super().__init__(items)
        self.status = status


_cache: OrderedDict = OrderedDict()
_budgets = {"search": deque(), "barcode": deque()}
_limits = {"search": 10, "barcode": 15}
_lock = Lock()
_CACHE_MAX = 512


def _cached(key):
    with _lock:
        item = _cache.get(key)
        if item and item[0] > time.monotonic():
            _cache.move_to_end(key)
            return True, item[1]
        _cache.pop(key, None)
        return False, None


def _remember(key, value):
    with _lock:
        _cache[key] = (time.monotonic() + (900 if value else 60), value)
        _cache.move_to_end(key)
        while len(_cache) > _CACHE_MAX:
            _cache.popitem(last=False)


def _allow(kind: str) -> bool:
    with _lock:
        now = time.monotonic()
        timestamps = _budgets[kind]
        while timestamps and now - timestamps[0] >= 60:
            timestamps.popleft()
        if len(timestamps) >= _limits[kind]:
            return False
        timestamps.append(now)
        return True


def _nutriment(nutriments: dict[str, Any], *keys: str) -> float | None:
    for key in keys:
        val = nutriments.get(key)
        if val is not None:
            try:
                number = float(val)
                if math.isfinite(number) and number >= 0:
                    return number
            except (TypeError, ValueError):
                continue
    return None


def _normalize_product(product: dict[str, Any], code: str) -> dict[str, Any]:
    nutriments = product.get("nutriments") or {}
    name = (
        product.get("product_name_ru")
        or product.get("product_name")
        or product.get("product_name_en")
        or ""
    )
    calories = _nutriment(
        nutriments,
        "energy-kcal_100g",
        "energy_kcal_100g",
    )
    protein = _nutriment(nutriments, "proteins_100g")
    fat = _nutriment(nutriments, "fat_100g")
    carbs = _nutriment(nutriments, "carbohydrates_100g")
    basis = str(product.get("nutrition_data_per", "")).lower().replace(" ", "")
    quantity_unit = str(product.get("product_quantity_unit", "")).lower().strip()
    if basis == "100ml" or quantity_unit in {"ml", "cl", "dl", "l"}:
        calories = protein = fat = carbs = None
    is_complete = all(v is not None for v in (calories, protein, fat, carbs))
    return {
        "barcode": code,
        "name": str(name).strip(),
        "brand": (product.get("brands") or "").strip() or None,
        "calories_100g": calories,
        "protein_g_100g": protein,
        "fat_g_100g": fat,
        "carbs_g_100g": carbs,
        "off_image_url": product.get("image_front_url"),
        "source": "openfoodfacts",
        "is_complete": is_complete,
    }


async def fetch_product_by_barcode(code: str) -> dict[str, Any] | None:
    barcode = code.strip()
    if not barcode:
        return None
    key = ("barcode", barcode)
    found, cached = _cached(key)
    if found:
        return cached.copy() if cached else None
    headers = {"User-Agent": USER_AGENT}
    params = {"fields": OFF_FIELDS, "lc": "ru"}
    malformed = False
    async with httpx.AsyncClient(timeout=6.0, headers=headers) as client:
        for url_tpl in (OFF_RU_PRODUCT_URL, OFF_WORLD_PRODUCT_URL):
            if not _allow("barcode"):
                return None
            try:
                resp = await client.get(url_tpl.format(code=barcode), params=params)
                if resp.status_code == 404:
                    continue
                resp.raise_for_status()
                data = resp.json()
                if data.get("status") == 1 and data.get("product"):
                    item = _normalize_product(data["product"], barcode)
                    if not item["name"]:
                        malformed = True
                        continue
                    _remember(key, item)
                    return item.copy()
                if data.get("status") != 0:
                    return None
            except (httpx.HTTPError, ValueError, AttributeError, TypeError):
                logger.warning("OFF barcode provider unavailable")
                return None
    if not malformed:
        _remember(key, None)
    return None


async def _search_region(
    client: httpx.AsyncClient, url: str, params: dict[str, Any],
) -> SearchResults:
    if not _allow("search"):
        return SearchResults(status="rate_limited")
    try:
        resp = await client.get(url, params=params)
        resp.raise_for_status()
        data = resp.json()
        if not isinstance(data, dict) or not isinstance(data.get("products"), list):
            return SearchResults(status="unavailable")
    except httpx.HTTPStatusError as exc:
        return SearchResults(status="rate_limited" if exc.response.status_code == 429 else "unavailable")
    except (httpx.RequestError, ValueError):
        return SearchResults(status="unavailable")

    products = data["products"]
    out = SearchResults()
    seen: set[str] = set()
    for product in products:
        if not isinstance(product, dict):
            continue
        code = str(product.get("code") or "").strip()
        if not code or code in seen:
            continue
        item = _normalize_product(product, code)
        if item["name"]:
            out.append(item)
            seen.add(code)
    return SearchResults(status="unavailable") if products and not out else out


async def search_products(query: str, page_size: int = 20) -> list[dict[str, Any]]:
    q = " ".join(query.split())
    if len(q) < 2:
        return SearchResults()
    key = ("search", q.casefold(), page_size)
    found, cached = _cached(key)
    if found:
        return SearchResults(item.copy() for item in cached)
    headers = {"User-Agent": USER_AGENT}
    params = {
        "search_terms": q,
        "search_simple": 1,
        "action": "process",
        "json": 1,
        "page_size": page_size,
        "lc": "ru",
        "fields": OFF_FIELDS,
    }
    async with httpx.AsyncClient(timeout=8.0, headers=headers) as client:
        ru = await _search_region(client, OFF_RU_SEARCH_URL, params)
        result = ru
        cacheable = ru.status == "success"
        if len(ru) <= 1 and ru.status != "rate_limited":
            world = await _search_region(client, OFF_WORLD_SEARCH_URL, params)
            cacheable = world.status == "success"
            if world.status == "success":
                unique = {item["barcode"]: item for item in world}
                unique.update({item["barcode"]: item for item in ru})
                # Preserve the priority of results from the Russian catalogue.
                seen_ru = {item["barcode"] for item in ru}
                result = SearchResults(list(ru) + [item for code, item in unique.items() if code not in seen_ru])
            elif not ru:
                result = world

    for item in result:
        code = barcode_utils.clean_barcode(item["barcode"])
        if code:
            _remember(("barcode", barcode_utils.to_ean13(code)), item)
    if cacheable:
        _remember(key, result)
    return SearchResults((item.copy() for item in result), status=result.status)
