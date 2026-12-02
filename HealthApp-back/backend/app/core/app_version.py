"""Принудительное обновление приложения.

Android-клиент присылает заголовок X-App-Version-Code. Если версия ниже
APP_MIN_VERSION_CODE, API отвечает 426, а приложение показывает экран «Обновите приложение».
Запросы без заголовка (браузер, curl, тесты) не блокируются.
"""

from __future__ import annotations

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.core.config import settings

VERSION_HEADER = "X-App-Version-Code"
_EXEMPT_EXACT = {"/", "/healthz", "/openapi.json", "/docs", "/redoc"}
_EXEMPT_PREFIXES = ("/meta/",)


def install_app_version_gate(app: FastAPI) -> None:
    @app.middleware("http")
    async def app_version_gate(request: Request, call_next):
        minimum = settings.APP_MIN_VERSION_CODE
        raw = request.headers.get(VERSION_HEADER)
        path = request.url.path
        if minimum > 0 and raw and path not in _EXEMPT_EXACT and not path.startswith(_EXEMPT_PREFIXES):
            try:
                code = int(raw)
            except ValueError:
                code = None
            if code is not None and code < minimum:
                return JSONResponse(
                    status_code=426,
                    content={
                        "detail": "Эта версия приложения больше не поддерживается. Обновите приложение.",
                        "code": "app_update_required",
                        "min_version_code": minimum,
                        "store_url": settings.APP_STORE_URL,
                    },
                )
        return await call_next(request)
