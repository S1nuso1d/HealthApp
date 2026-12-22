"""Server-to-server M04 client. The URL and secrets are operator configuration only."""
import secrets
import re
from urllib.parse import urlsplit

import httpx
from fastapi import HTTPException
from pydantic import ValidationError
from sqlalchemy.orm import Session
from app.db.diary_lock import lock_diary_owner
from app.models.integration_credential import IntegrationCredential

from app.core.config import settings
from app.schemas.receptoria import RecipePage, RecipeView

_TICKET = re.compile(r"^[A-Za-z0-9_-]{22,58}$")
_USERNAME = re.compile(r"^[A-Za-z0-9_]{5,32}$")

def _configured_base() -> str:
    raw = settings.RECEPTORIA_BASE_URL
    try:
        u = urlsplit(raw)
        _ = u.port
    except ValueError:
        raise HTTPException(503, "Связь с Receptoria пока недоступна.") from None
    safe_transport = u.scheme == "https" or (
        not settings.is_production and u.scheme == "http" and u.hostname in {"127.0.0.1", "localhost", "::1"}
    )
    if (not settings.RECEPTORIA_ENABLED or not safe_transport or not u.hostname
        or u.username or u.password or u.query or u.fragment or u.path not in ("", "/")
        or len(settings.RECEPTORIA_SERVICE_TOKEN) < 32
        or not _USERNAME.fullmatch(settings.RECEPTORIA_BOT_USERNAME)):
        raise HTTPException(503, "Связь с Receptoria пока недоступна.")
    return raw.rstrip("/") + "/api/integration/v1"

_PROVIDER = "receptoria_m04"
_REF = re.compile(r"^[a-f0-9]{64}$")

def account_ref(db: Session, user_id: int, *, create: bool = False) -> str | None:
    """Non-reused, encrypted random reference in existing owner-scoped credential storage.

    Provider status remains exclusively in Receptoria. Only explicit start allocates a ref.
    User deletion removes the local reference; a later recycled numeric ID gets a new one.
    """
    if create:
        _configured_base()
        lock_diary_owner(db, user_id)
    row = db.query(IntegrationCredential).filter_by(user_id=user_id, provider=_PROVIDER).order_by(
        IntegrationCredential.id).first()
    if row is not None:
        if not _REF.fullmatch(row.access_token or "") or row.access_secret != "m04-ref-v1":
            if create:
                db.rollback()
            raise HTTPException(503, "Связь не может быть восстановлена. Обратитесь в поддержку.")
        ref = row.access_token
    elif create:
        ref = secrets.token_hex(32)
        db.add(IntegrationCredential(user_id=user_id, provider=_PROVIDER,
                                     access_token=ref, access_secret="m04-ref-v1"))
    else:
        return None
    if create:
        # Release the owner lock before a network call.
        db.commit()
    return ref

def _call(method: str, op: str, ref: str, *, json_body: bool = False, query: dict[str, int] | None = None) -> dict:
    base = _configured_base()
    if not _REF.fullmatch(ref):
        raise HTTPException(404, "Рецепт или связь недоступны.")
    try:
        with httpx.Client(timeout=8.0, follow_redirects=False, trust_env=False) as client:
            response = client.request(
                method, base + op,
                headers={"Authorization": "Bearer " + settings.RECEPTORIA_SERVICE_TOKEN},
                **({"json": {"health_ref": ref}} if json_body else {"params": {**(query or {}), "health_ref": ref}}),
            )
        if response.status_code in (403, 404):
            raise HTTPException(404, "Рецепт или связь недоступны.")
        if response.status_code in (409, 410):
            raise HTTPException(409, "Не удалось подтвердить связь. Начните заново.")
        if response.status_code != 200 or len(response.content) > 512_000:
            raise HTTPException(503, "Receptoria временно недоступна. Повторите позже.")
        result = response.json()
        if not isinstance(result, dict):
            raise ValueError("invalid shape")
        return result
    except (httpx.HTTPError, ValueError, UnicodeError):
        # Never echo URLs, tickets, upstream error bodies or secrets.
        raise HTTPException(503, "Receptoria временно недоступна. Повторите позже.") from None

def status(ref: str) -> bool:
    data = _call("GET", "/links/status", ref)
    if type(data.get("linked")) is not bool:
        raise HTTPException(503, "Receptoria вернула некорректный статус.")
    return data["linked"]

def start(ref: str) -> dict:
    data = _call("POST", "/links/start", ref, json_body=True)
    ticket = data.get("ticket")
    if not isinstance(ticket, str) or not _TICKET.fullmatch(ticket):
        raise HTTPException(503, "Не удалось начать привязку.")
    return {"telegram_url": f"https://t.me/{settings.RECEPTORIA_BOT_USERNAME}?start=link_{ticket}",
            "expires_at": data.get("expires_at")}

def revoke(ref: str) -> bool:
    data = _call("POST", "/links/revoke", ref, json_body=True)
    if data.get("linked") is not False:
        raise HTTPException(503, "Не удалось подтвердить отключение.")
    return False

def recipe(ref: str, recipe_id: str) -> RecipeView:
    if not re.fullmatch(r"[A-Za-z0-9_-]{1,128}", recipe_id):
        raise HTTPException(404, "Рецепт недоступен.")
    data = _call("GET", "/recipes/" + recipe_id, ref)
    try:
        result = RecipeView.model_validate(data)
    except ValidationError:
        raise HTTPException(503, "Receptoria вернула некорректный рецепт.") from None
    if result.recipe_id != recipe_id:
        raise HTTPException(503, "Receptoria вернула некорректный рецепт.")
    return result



def recipes(ref: str, limit: int, offset: int) -> RecipePage:
    data = _call("GET", "/recipes", ref, query={"limit": limit, "offset": offset})
    try:
        page = RecipePage.model_validate(data)
        if (page.limit, page.offset) != (limit, offset) or len(page.items) > min(limit, max(0, page.total - offset)):
            raise ValueError("invalid page")
        if len({item.recipe_id for item in page.items}) != len(page.items):
            raise ValueError("duplicate recipe identifiers")
        return page
    except (ValidationError, ValueError):
        raise HTTPException(503, "Receptoria вернула некорректный список рецептов.") from None
