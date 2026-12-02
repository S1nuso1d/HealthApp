"""Штрихкоды: очистка, проверка контрольной цифры и страна по префиксу GS1.

Модуль без зависимостей от БД и FastAPI.
"""

from __future__ import annotations

import re

_NON_DIGITS = re.compile(r"\D+")

# Префиксы GS1 (первые 3 цифры EAN-13) для России и ближайших стран. Префикс говорит,
# где зарегистрирован производитель, но не где продаётся товар — используем как подсказку.
_COUNTRY_PREFIXES: list[tuple[int, int, str]] = [
    (460, 469, "RU"),
    (470, 470, "KG"),
    (474, 474, "EE"),
    (475, 475, "LV"),
    (476, 476, "AZ"),
    (477, 477, "LT"),
    (478, 478, "UZ"),
    (481, 481, "BY"),
    (482, 482, "UA"),
    (484, 484, "MD"),
    (485, 485, "AM"),
    (486, 486, "GE"),
    (487, 487, "KZ"),
]


def _checksum_ok(digits: str) -> bool:
    body, check = digits[:-1], int(digits[-1])
    total = sum(int(ch) * (3 if i % 2 == 0 else 1) for i, ch in enumerate(reversed(body)))
    return (10 - total % 10) % 10 == check


def clean_barcode(raw: str | None) -> str | None:
    """Оставляет цифры и проверяет длину (8/12/13/14) и контрольную цифру.

    None — код нечитаем или распознан с ошибкой: искать по нему не нужно, иначе
    опечатка в одной цифре вернёт чужой продукт.
    """
    digits = _NON_DIGITS.sub("", raw or "")
    if len(digits) not in (8, 12, 13, 14):
        return None
    return digits if _checksum_ok(digits) else None


def to_ean13(code: str) -> str:
    """UPC-A (12 цифр) и GTIN-14 с ведущим нулём приводит к EAN-13; EAN-8 не трогает."""
    if len(code) == 12:
        return "0" + code
    if len(code) == 14 and code.startswith("0"):
        return code[1:]
    return code


def country_hint(code: str) -> str | None:
    """Страна регистрации производителя по префиксу (RU, BY, KZ…) или None."""
    ean = to_ean13(code)
    if len(ean) != 13:
        return None
    prefix = int(ean[:3])
    for low, high, country in _COUNTRY_PREFIXES:
        if low <= prefix <= high:
            return country
    return None
