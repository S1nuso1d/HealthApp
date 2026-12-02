import anyio
from fastapi import APIRouter, Depends, File, HTTPException, UploadFile, status
from pydantic import BaseModel, Field

from app.api.deps import get_current_user
from app.core.rate_limit import enforce_key_limit
from app.models.user import User
from app.services.label_ocr import (
    MAX_IMAGE_BYTES,
    LabelImageError,
    LabelOcrUnavailable,
    extract_text,
)
from app.services.nutrition_label_parser import parse_label_text

router = APIRouter(prefix="/meal/label", tags=["Food catalog"])


class LabelTextBody(BaseModel):
    text: str = Field(..., min_length=1, max_length=20000, description="Текст этикетки (из любого OCR)")


@router.post(
    "/parse",
    summary="Разобрать текст этикетки в КБЖУ на 100 г",
    description="Принимает уже распознанный текст и возвращает значения и предупреждения. Результат нужно показать пользователю на подтверждение.",
)
def parse_text(body: LabelTextBody, current_user: User = Depends(get_current_user)):
    return parse_label_text(body.text)


@router.post(
    "/ocr",
    summary="Распознать фото таблицы пищевой ценности",
    description="Фото -> текст (Tesseract) -> КБЖУ на 100 г. До 6 МБ, 20 запросов в час на пользователя.",
)
async def ocr_label(file: UploadFile = File(...), current_user: User = Depends(get_current_user)):
    enforce_key_limit(f"label_ocr:{current_user.id}", "20/3600")
    data = await file.read(MAX_IMAGE_BYTES + 1)
    try:
        text = await anyio.to_thread.run_sync(extract_text, data)
    except LabelImageError as exc:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail=str(exc)) from exc
    except LabelOcrUnavailable as exc:
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail="Распознавание фото сейчас недоступно. Введите значения вручную.",
        ) from exc
    return {"text": text, "parsed": parse_label_text(text)}
