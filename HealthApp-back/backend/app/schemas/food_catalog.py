from urllib.parse import urlparse

from pydantic import BaseModel, ConfigDict, Field, field_validator


def _trusted_image_url(value: str | None) -> str | None:
    """Ссылка на фото продукта должна вести на Open Food Facts.

    Каталог общий: произвольный адрес, который сохранил один пользователь, загружали бы
    телефоны всех остальных — это раскрытие их IP-адресов и «пиксель слежения».
    Посторонние ссылки молча отбрасываем (запись при этом сохраняется).
    """
    if not value:
        return None
    parsed = urlparse(value.strip())
    host = (parsed.hostname or "").lower()
    if parsed.scheme == "https" and (host == "openfoodfacts.org" or host.endswith(".openfoodfacts.org")):
        return value.strip()
    return None


class FoodCatalogItemOut(BaseModel):
    id: int | None = None
    barcode: str | None = None
    name: str
    brand: str | None = None
    calories_100g: float | None = None
    protein_g_100g: float | None = None
    fat_g_100g: float | None = None
    carbs_g_100g: float | None = None
    image_url: str | None = None
    source: str = "user"
    is_complete: bool = False
    needs_completion: bool = False

    model_config = ConfigDict(from_attributes=True)


class FoodCatalogSearchResponse(BaseModel):
    items: list[FoodCatalogItemOut] = Field(default_factory=list)
    has_more: bool = False
    remote_status: str | None = None


class FoodCatalogUpsertBody(BaseModel):
    barcode: str | None = None
    name: str | None = None
    brand: str | None = None
    calories_100g: float | None = None
    protein_g_100g: float | None = None
    fat_g_100g: float | None = None
    carbs_g_100g: float | None = None
    off_image_url: str | None = None

    @field_validator("off_image_url")
    @classmethod
    def _only_open_food_facts_images(cls, v: str | None) -> str | None:
        return _trusted_image_url(v)
