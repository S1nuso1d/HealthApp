from fastapi import APIRouter

from app.core.config import settings

router = APIRouter(prefix="/meta", tags=["Meta"])


@router.get("/app-config", summary="Минимальная и последняя версии приложения")
def app_config():
    """Публичный эндпоинт: приложение может узнать, нужно ли обновиться, до входа в аккаунт."""
    return {
        "min_version_code": settings.APP_MIN_VERSION_CODE,
        "latest_version_code": settings.APP_LATEST_VERSION_CODE,
        "store_url": settings.APP_STORE_URL,
    }
