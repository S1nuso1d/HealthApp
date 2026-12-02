"""Постраничная выдача для списков, которые растут без границ (история еды, воды, сна…).

Обратная совместимость: ответ остаётся простым списком. Сколько записей вернулось —
ограничивают `limit`/`offset`, а признак «есть ещё» приходит заголовком `X-Has-More`.
"""

from __future__ import annotations

from typing import Any, Callable

from fastapi import Query, Response


class Page:
    def __init__(self, response: Response, limit: int, offset: int) -> None:
        self.response = response
        self.limit = limit
        self.offset = offset

    def apply(self, query: Any) -> list:
        rows = query.offset(self.offset).limit(self.limit + 1).all()
        has_more = len(rows) > self.limit
        if has_more:
            rows = rows[: self.limit]
        self.response.headers["X-Has-More"] = "true" if has_more else "false"
        self.response.headers["X-Page-Limit"] = str(self.limit)
        return rows


def page_params(default: int = 1000, maximum: int = 5000) -> Callable[..., Page]:
    def dependency(
        response: Response,
        limit: int = Query(default, ge=1, le=maximum, description="Сколько записей вернуть"),
        offset: int = Query(0, ge=0, description="Сколько записей пропустить"),
    ) -> Page:
        return Page(response, limit, offset)

    return dependency
