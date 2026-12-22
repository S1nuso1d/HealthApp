from __future__ import annotations

import logging
import re
import time
from functools import partial

import anyio
from sqlalchemy import case, func, or_
from sqlalchemy.orm import Session

from app.core.config import settings
from app.models.food_catalog import FoodCatalogItem
from app.schemas.food_catalog import FoodCatalogItemOut, FoodCatalogUpsertBody
from app.services import barcode_utils, fatsecret_catalog, fatsecret_client, openfoodfacts_client
from app.services.food_image_storage import find_food_image_path


logger = logging.getLogger(__name__)

# Короткий кэш в памяти для FatSecret: экономит запросы при повторных сканированиях.
# Данные FatSecret в общий каталог НЕ сохраняем — условия их API могут запрещать хранение.
_FS_CACHE: dict[str, tuple[float, dict | None]] = {}
_FS_TTL_HIT = 3600.0
_FS_TTL_MISS = 600.0
_FS_CACHE_MAX = 2000


def _has_full_macros(
    calories: float | None,
    protein: float | None,
    fat: float | None,
    carbs: float | None,
) -> bool:
    return all(v is not None for v in (calories, protein, fat, carbs))


def _complete_item(item: FoodCatalogItem) -> bool:
    return _has_full_macros(
        item.calories_100g, item.protein_g_100g, item.fat_g_100g, item.carbs_g_100g,
    )


def _image_url_for(item: FoodCatalogItem, request_base: str | None = None) -> str | None:
    if find_food_image_path(item.id):
        base = (request_base or "").rstrip("/")
        return f"{base}/meal/foods/catalog/{item.id}/image" if base else f"/meal/foods/catalog/{item.id}/image"
    return item.off_image_url


def item_to_out(item: FoodCatalogItem, request_base: str | None = None) -> FoodCatalogItemOut:
    complete = _complete_item(item)
    return FoodCatalogItemOut(
        id=item.id,
        barcode=item.barcode,
        name=item.name,
        brand=item.brand,
        calories_100g=item.calories_100g,
        protein_g_100g=item.protein_g_100g,
        fat_g_100g=item.fat_g_100g,
        carbs_g_100g=item.carbs_g_100g,
        image_url=_image_url_for(item, request_base),
        source=item.source,
        is_complete=complete,
        needs_completion=not complete,
    )


def dict_to_out(data: dict, request_base: str | None = None) -> FoodCatalogItemOut:
    complete = _has_full_macros(*(data.get(k) for k in ("calories_100g", "protein_g_100g", "fat_g_100g", "carbs_g_100g")))
    return FoodCatalogItemOut(
        id=data.get("id"),
        barcode=data.get("barcode"),
        name=data["name"],
        brand=data.get("brand"),
        calories_100g=data.get("calories_100g"),
        protein_g_100g=data.get("protein_g_100g"),
        fat_g_100g=data.get("fat_g_100g"),
        carbs_g_100g=data.get("carbs_g_100g"),
        image_url=data.get("off_image_url"),
        source=data.get("source", "openfoodfacts"),
        is_complete=complete,
        needs_completion=not complete,
    )


def get_by_barcode(db: Session, barcode: str) -> FoodCatalogItem | None:
    code = barcode.strip()
    if not code:
        return None
    return db.query(FoodCatalogItem).filter(FoodCatalogItem.barcode == code).first()


def get_by_barcodes(db: Session, barcodes: list[str]) -> dict[str, FoodCatalogItem]:
    """Один запрос вместо одного на каждый штрихкод из результатов поиска."""
    codes = [c.strip() for c in barcodes if c and c.strip()]
    if not codes:
        return {}
    rows = (
        db.query(FoodCatalogItem)
        .filter(FoodCatalogItem.barcode.in_(codes))
        .all()
    )
    return {row.barcode: row for row in rows if row.barcode}


def _fold_food(value: str | None) -> str:
    return (value or "").casefold().replace("\u0451", "\u0435")


def _one_typo(left: str, right: str) -> bool:
    if left == right or abs(len(left) - len(right)) > 1:
        return False
    if len(left) != len(right):
        short, long = sorted((left, right), key=len)
        return any(long[:i] + long[i + 1:] == short for i in range(len(long)))
    different = [i for i, (a, b) in enumerate(zip(left, right)) if a != b]
    if len(different) == 1:
        return True
    if len(different) != 2:
        return False
    a, b = different
    return b == a + 1 and left[a] == right[b] and left[b] == right[a]


def search_local(db: Session, query: str, limit: int = 12) -> list[FoodCatalogItem]:
    term = _fold_food(query.strip())
    fields = (FoodCatalogItem.name, FoodCatalogItem.brand, FoodCatalogItem.barcode)
    if db.get_bind().dialect.name == "sqlite":
        connection = db.connection().connection.driver_connection
        connection.create_function("healthapp_casefold", 1, _fold_food)
        fields = tuple(func.healthapp_casefold(field) for field in fields)
    else:
        fields = tuple(func.replace(func.lower(field), "\u0451", "\u0435") for field in fields)
    name, brand, barcode = fields
    rank = case(
        (barcode == term, 0), (name == term, 1),
        (name.startswith(term, autoescape=True), 2),
        (name.contains(term, autoescape=True), 3),
        (brand == term, 4), else_=5,
    )
    base = db.query(FoodCatalogItem)
    recency = (
        FoodCatalogItem.is_complete.desc(), FoodCatalogItem.updated_at.desc(), FoodCatalogItem.id.desc(),
    )
    exact = (
        base.filter(or_(*(field.contains(term, autoescape=True) for field in fields)))
        .order_by(rank, *recency)
        .limit(limit)
        .all()
    )
    if exact or len(term) < 5 or len(term) > 32 or not term.isalpha():
        return exact

    # Disjoint two-letter anchors keep the fallback bounded. For a character
    # transposition at the centre, the outer fragments normally stay intact.
    candidates = (
        base.filter(or_(name.contains(term[:2], autoescape=True), name.contains(term[-2:], autoescape=True)))
        .order_by(*recency)
        .limit(256)
        .all()
    )
    matches = [
        row for row in candidates
        if any(_one_typo(term, token) for token in re.findall(r"[^\W\d_]+", _fold_food(row.name)))
    ]
    return sorted(matches, key=lambda row: len(_fold_food(row.name).split()))[:limit]


def upsert_item(
    db: Session,
    body: FoodCatalogUpsertBody,
    user_id: int,
    *,
    source: str = "user",
    existing: FoodCatalogItem | None = None,
    lookup_existing: bool = True,
    commit: bool = True,
) -> FoodCatalogItem:
    barcode = body.barcode.strip() if body.barcode else None
    row = existing
    if row is None and barcode and lookup_existing:
        row = get_by_barcode(db, barcode)

    if row is None:
        row = FoodCatalogItem(
            barcode=barcode,
            name=(body.name or "").strip() or "Продукт",
            brand=body.brand,
            calories_100g=body.calories_100g,
            protein_g_100g=body.protein_g_100g,
            fat_g_100g=body.fat_g_100g,
            carbs_g_100g=body.carbs_g_100g,
            off_image_url=body.off_image_url,
            source=source,
            created_by_user_id=user_id,
        )
        db.add(row)
    else:
        # Каталог общий для всех пользователей, поэтому ошибочная или злонамеренная правка
        # (калории «999» у чужого продукта) увидели бы все. Перезаписывать значения может только
        # автор своей пользовательской записи и импорт из Open Food Facts; остальные лишь
        # ДОПОЛНЯЮТ пустые поля.
        trusted = source == "openfoodfacts" or (
            row.created_by_user_id == user_id and row.source in ("user", "user_completed")
        )

        def _take(current, incoming):
            if incoming is None:
                return current
            return incoming if (trusted or current is None) else current

        if body.name and trusted:
            row.name = body.name.strip() or row.name
        if body.brand is not None and (trusted or not row.brand):
            row.brand = body.brand
        row.calories_100g = _take(row.calories_100g, body.calories_100g)
        row.protein_g_100g = _take(row.protein_g_100g, body.protein_g_100g)
        row.fat_g_100g = _take(row.fat_g_100g, body.fat_g_100g)
        row.carbs_g_100g = _take(row.carbs_g_100g, body.carbs_g_100g)
        if body.off_image_url and not row.off_image_url:
            row.off_image_url = body.off_image_url
        if source == "user_completed":
            row.source = "user_completed"

    row.is_complete = _has_full_macros(
        row.calories_100g,
        row.protein_g_100g,
        row.fat_g_100g,
        row.carbs_g_100g,
    )
    if commit:
        db.commit()
        db.refresh(row)
    else:
        # flush проставляет row.id, нужный для ссылки на картинку, но не завершает
        # транзакцию — вызывающий код коммитит один раз для всей пачки
        db.flush()
    return row


def merge_off_into_db(
    db: Session,
    off_data: dict,
    user_id: int,
    *,
    existing: FoodCatalogItem | None = None,
    lookup_existing: bool = True,
    commit: bool = True,
) -> FoodCatalogItem:
    body = FoodCatalogUpsertBody(
        barcode=off_data.get("barcode"),
        name=off_data["name"],
        brand=off_data.get("brand"),
        calories_100g=off_data.get("calories_100g"),
        protein_g_100g=off_data.get("protein_g_100g"),
        fat_g_100g=off_data.get("fat_g_100g"),
        carbs_g_100g=off_data.get("carbs_g_100g"),
        off_image_url=off_data.get("off_image_url"),
    )
    if existing is None and lookup_existing:
        existing = get_by_barcode(db, body.barcode or "")
    source = "openfoodfacts" if off_data.get("source") == "openfoodfacts" else "user"
    if existing and _complete_item(existing):
        return existing
    if existing:
        merged = FoodCatalogUpsertBody(
            barcode=body.barcode,
            name=existing.name or body.name,
            brand=existing.brand or body.brand,
            calories_100g=existing.calories_100g if existing.calories_100g is not None else body.calories_100g,
            protein_g_100g=existing.protein_g_100g if existing.protein_g_100g is not None else body.protein_g_100g,
            fat_g_100g=existing.fat_g_100g if existing.fat_g_100g is not None else body.fat_g_100g,
            carbs_g_100g=existing.carbs_g_100g if existing.carbs_g_100g is not None else body.carbs_g_100g,
            off_image_url=existing.off_image_url or body.off_image_url,
        )
        return upsert_item(
            db,
            merged,
            user_id,
            source=existing.source,
            existing=existing,
            lookup_existing=False,
            commit=commit,
        )
    return upsert_item(
        db,
        body,
        user_id,
        source=source,
        existing=existing,
        lookup_existing=lookup_existing,
        commit=commit,
    )


async def _fatsecret_lookup(ean: str) -> dict | None:
    """Нормализованный продукт из FatSecret (на 100 г) или None; ошибки не пробрасываем."""
    key, secret = settings.FATSECRET_CONSUMER_KEY, settings.FATSECRET_CONSUMER_SECRET
    if not key or not secret:
        return None
    now = time.monotonic()
    cached = _FS_CACHE.get(ean)
    if cached and cached[0] > now:
        return cached[1]
    try:
        payload = await anyio.to_thread.run_sync(
            partial(
                fatsecret_client.lookup_food_by_barcode,
                key,
                secret,
                ean,
                region=settings.FATSECRET_REGION,
                language=settings.FATSECRET_LANGUAGE,
            )
        )
    except Exception:  # noqa: BLE001 — сбой внешнего сервиса не должен ломать сканирование
        logger.warning("fatsecret: поиск по штрихкоду не удался", exc_info=True)
        return None
    product = fatsecret_catalog.parse_fatsecret_food(payload, ean) if payload else None
    if len(_FS_CACHE) >= _FS_CACHE_MAX:
        _FS_CACHE.clear()
    _FS_CACHE[ean] = (now + (_FS_TTL_HIT if product else _FS_TTL_MISS), product)
    return product


async def resolve_barcode(db: Session, code: str, user_id: int, request_base: str) -> FoodCatalogItemOut | None:
    """Порядок: наш каталог -> Open Food Facts -> FatSecret (если настроен).

    Код с неверной контрольной цифрой отбрасываем сразу: ошибка распознавания в одной цифре
    иначе вернула бы чужой продукт.
    """
    normalized = barcode_utils.clean_barcode(code)
    if normalized is None:
        return None
    ean = barcode_utils.to_ean13(normalized)

    local = get_by_barcode(db, ean)
    if local is None and normalized != ean:
        local = get_by_barcode(db, normalized)
    if local and _complete_item(local):
        return item_to_out(local, request_base)

    off = await openfoodfacts_client.fetch_product_by_barcode(ean)
    if off:
        row = merge_off_into_db(db, off, user_id)
        return item_to_out(row, request_base)

    fatsecret = await _fatsecret_lookup(ean)
    if fatsecret and not (local and _complete_item(local)):
        # Неполную запись из нашего каталога FatSecret не затирает: показываем его
        # результат пользователю, а решение «сохранить» остаётся за ним (через /foods/catalog).
        return dict_to_out(fatsecret, request_base)

    if local:
        return item_to_out(local, request_base)
    return None


def _barcode_key(value: str | None) -> str | None:
    if not value:
        return None
    clean = barcode_utils.clean_barcode(value)
    return barcode_utils.to_ean13(clean) if clean else value.strip()


async def search_foods(
    db: Session,
    query: str,
    user_id: int,
    request_base: str,
    *,
    limit: int = 20,
    offset: int = 0,
    remote: bool = True,
) -> tuple[list[FoodCatalogItemOut], bool, str]:
    if len(query.strip()) < 2:
        return [], False, "success" if remote else "local_only"
    rows = search_local(db, query, limit=200)
    items: list[FoodCatalogItemOut] = []
    seen_barcodes: set[str] = set()
    seen_ids: set[int] = set()

    def append(item: FoodCatalogItemOut) -> None:
        key = _barcode_key(item.barcode)
        if (key and key in seen_barcodes) or (item.id is not None and item.id in seen_ids):
            return
        if key:
            seen_barcodes.add(key)
        if item.id is not None:
            seen_ids.add(item.id)
        items.append(item)

    for row in rows:
        append(item_to_out(row, request_base))
    if not remote:
        return items[offset:offset + limit], len(items) > offset + limit, "local_only"
    off_hits = await openfoodfacts_client.search_products(query)
    existing = get_by_barcodes(
        db, [str(hit["barcode"]) for hit in off_hits if hit.get("barcode")]
    )
    for hit in off_hits:
        row = existing.get(str(hit.get("barcode")))
        append(item_to_out(row, request_base) if row else dict_to_out(hit, request_base))
    items = items[:200]
    return items[offset:offset + limit], len(items) > offset + limit, getattr(off_hits, "status", "success")
