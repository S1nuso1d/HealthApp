"""Разбор текста с этикетки «пищевая ценность» (русский и английский).

Вход — текст, который вернул любой OCR; выход — значения на 100 г и предупреждения.
Модуль без зависимостей от БД, FastAPI и самого OCR, поэтому легко тестируется.

Распознавание цифр на фото ошибается, поэтому результат всегда показывается
пользователю на подтверждение, а проверки ниже помогают заметить явные ошибки.
"""

from __future__ import annotations

import re

_NUM = r"(\d{1,4}(?:[.,]\d{1,2})?)"
_KCAL_UNITS = r"(?:ккал|kcal|kcai|ккaл)"
_SUB_ROW_MARKS = ("насыщ", "saturat", "trans", "транс", "в т.ч", "в том числе", "of which")


def _to_float(raw: str) -> float:
    return float(raw.replace(",", "."))


def _normalize(text: str) -> str:
    text = text.lower().replace("ё", "е")
    return re.sub(r"[ \t\r\f\v]+", " ", text)


def _find_macro(text: str, keyword_pattern: str) -> float | None:
    """Первое число после слова-названия, пропуская строки «в том числе насыщенные…»."""
    for match in re.finditer(keyword_pattern + r"[^\d\n]{0,15}?" + _NUM, text):
        before = text[max(0, match.start() - 14): match.start()]
        if any(mark in before for mark in _SUB_ROW_MARKS):
            continue
        return _to_float(match.group(match.lastindex))
    return None


def _find_energy(text: str) -> tuple[float | None, bool]:
    """(ккал, найдено_в_кДж). Значение в ккал предпочтительнее пересчёта из кДж."""
    match = re.search(_NUM + r"\s*" + _KCAL_UNITS, text)
    if match:
        return _to_float(match.group(1)), False
    match = re.search(_KCAL_UNITS + r"[ ,.:]{0,4}" + _NUM, text)
    if match:
        return _to_float(match.group(1)), False
    match = re.search(_NUM + r"\s*(?:кдж|kj)", text)
    if match:
        return round(_to_float(match.group(1)) / 4.184), True
    return None, False


def parse_label_text(text: str) -> dict:
    t = _normalize(text or "")
    warnings: list[str] = []

    kcal, from_kj = _find_energy(t)
    # [a-zа-я]* вместо \w*: OCR часто склеивает слово с числом ("жиры8г", "fat8qg"),
    # а \w* «съел» бы и цифру.
    protein = _find_macro(t, r"(?:белк[a-zа-я]*|протеин[a-zа-я]*|protein[a-zа-я]*)")
    fat = _find_macro(t, r"(?:жир[a-zа-я]*|\bfat(?![a-zа-я]))")
    carbs = _find_macro(t, r"(?:углевод[a-zа-я]*|carbohydrate[a-zа-я]*|\bcarbs?(?![a-zа-я]))")

    per100 = bool(re.search(r"(?:на|в|per|for)\s*100\s*(?:г|g|гр|мл|ml)\b", t))
    serving_match = re.search(r"(?:порци\w*|serving\w*)[^\d\n]{0,14}" + _NUM + r"\s*(?:г|g|гр|мл|ml)\b", t)
    basis = "per_100g"
    if not per100 and re.search(r"порци|serving", t):
        basis = "per_serving"
        if serving_match:
            grams = _to_float(serving_match.group(1))
            if grams > 0:
                factor = 100.0 / grams
                kcal = round(kcal * factor) if kcal is not None else None
                protein = round(protein * factor, 1) if protein is not None else None
                fat = round(fat * factor, 1) if fat is not None else None
                carbs = round(carbs * factor, 1) if carbs is not None else None
                basis = "per_serving_scaled"
        else:
            warnings.append("Значения указаны на порцию без массы порции: пересчитайте на 100 г вручную.")

    for name, value, limit in (
        ("Белки", protein, 100.0),
        ("Жиры", fat, 100.0),
        ("Углеводы", carbs, 100.0),
        ("Калорийность", kcal, 950.0),
    ):
        if value is not None and value > limit:
            warnings.append(f"{name}: {value:g} — слишком много на 100 г, проверьте число.")

    def sane(value: float | None, limit: float) -> float | None:
        return value if value is not None and 0 <= value <= limit else None

    protein, fat, carbs = sane(protein, 100.0), sane(fat, 100.0), sane(carbs, 100.0)
    kcal = sane(kcal, 950.0)

    macros_known = all(v is not None for v in (protein, fat, carbs))
    energy_estimated = False
    consistent = True
    if macros_known:
        calc = 4 * protein + 4 * carbs + 9 * fat  # type: ignore[operator]
        if kcal is None:
            kcal = float(round(calc))
            energy_estimated = True
        elif abs(kcal - calc) > max(30.0, 0.25 * kcal):
            consistent = False
            warnings.append("Калорийность не сходится с белками, жирами и углеводами — проверьте числа.")
    if from_kj:
        warnings.append("Калорийность пересчитана из кДж.")

    missing = [
        label
        for label, value in (("калорийность", kcal), ("белки", protein), ("жиры", fat), ("углеводы", carbs))
        if value is None
    ]
    if missing:
        warnings.append("Не удалось найти: " + ", ".join(missing) + ".")

    return {
        "calories_100g": kcal,
        "protein_g_100g": protein,
        "fat_g_100g": fat,
        "carbs_g_100g": carbs,
        "basis": basis,
        "energy_estimated": energy_estimated,
        "consistent": consistent,
        "complete": not missing,
        "warnings": warnings,
    }
