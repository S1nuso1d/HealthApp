import io

import pytest

from app.services.label_ocr import extract_text, ocr_available
from app.services.nutrition_label_parser import parse_label_text

pytestmark = pytest.mark.skipif(not ocr_available(), reason="Tesseract не установлен")


def _label_image() -> bytes:
    from PIL import Image, ImageDraw, ImageFont

    lines = ["Nutrition per 100 g", "Energy 250 kcal", "Protein 12 g", "Fat 8 g", "Carbohydrate 30 g"]
    image = Image.new("RGB", (1000, 520), "white")
    draw = ImageDraw.Draw(image)
    font = ImageFont.load_default(size=52)
    for i, line in enumerate(lines):
        draw.text((40, 30 + i * 95), line, fill="black", font=font)
    buf = io.BytesIO()
    image.save(buf, format="PNG")
    return buf.getvalue()


def test_photo_to_nutrition_values():
    parsed = parse_label_text(extract_text(_label_image()))
    assert parsed["calories_100g"] == 250.0
    assert parsed["protein_g_100g"] == 12.0 and parsed["fat_g_100g"] == 8.0 and parsed["carbs_g_100g"] == 30.0


def test_ocr_endpoint_rejects_non_images(client, auth_headers):
    resp = client.post("/meal/label/ocr", files={"file": ("x.txt", b"not an image", "text/plain")}, headers=auth_headers)
    assert resp.status_code == 400
