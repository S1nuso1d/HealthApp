"""Распознавание текста с фото этикетки (Tesseract).

Для русских этикеток нужны языковые данные `rus` (в Docker-образе ставятся пакетом
tesseract-ocr-rus). Если Tesseract не установлен, функции сообщают об этом, а остальное
приложение продолжает работать.
"""

from __future__ import annotations

import io

MAX_IMAGE_BYTES = 6 * 1024 * 1024
MAX_PIXELS = 40_000_000
TARGET_SIDE = 2000


class LabelOcrUnavailable(RuntimeError):
    """Tesseract или Pillow не установлены на сервере."""


class LabelImageError(ValueError):
    """Файл не удалось прочитать как изображение."""


def ocr_available() -> bool:
    try:
        import pytesseract

        pytesseract.get_tesseract_version()
        return True
    except Exception:  # noqa: BLE001
        return False


def extract_text(data: bytes) -> str:
    try:
        import pytesseract
        from PIL import Image, ImageOps, UnidentifiedImageError
    except ImportError as exc:  # pragma: no cover - зависит от окружения
        raise LabelOcrUnavailable("pytesseract/Pillow не установлены") from exc

    if len(data) > MAX_IMAGE_BYTES:
        raise LabelImageError("Файл слишком большой (не более 6 МБ)")

    Image.MAX_IMAGE_PIXELS = MAX_PIXELS
    try:
        image = Image.open(io.BytesIO(data))
        image.load()
    except (UnidentifiedImageError, Image.DecompressionBombError, OSError) as exc:
        raise LabelImageError("Не удалось прочитать изображение") from exc

    image = ImageOps.exif_transpose(image).convert("L")
    image = ImageOps.autocontrast(image)
    longest = max(image.size)
    if longest < 1200 or longest > TARGET_SIDE:
        scale = TARGET_SIDE / longest
        image = image.resize((max(1, int(image.width * scale)), max(1, int(image.height * scale))))

    try:
        languages = set(pytesseract.get_languages(config=""))
        lang = "rus+eng" if "rus" in languages else "eng"
        return pytesseract.image_to_string(image, lang=lang, config="--psm 6")
    except pytesseract.TesseractNotFoundError as exc:
        raise LabelOcrUnavailable("Tesseract не установлен") from exc
