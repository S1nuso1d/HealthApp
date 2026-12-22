from fastapi import APIRouter, Depends, HTTPException

from app.api.deps import get_current_user
from app.core.config import settings
from app.core.rate_limit import enforce_key_limit
from app.llm.llm_client import LLMClient, LLMClientError
from app.models.user import User
from app.services.recipe_text_parse import DraftInput, RecipeDraft, SYSTEM_PROMPT, validated_draft

router = APIRouter()


@router.post("/recipes/parse", response_model=RecipeDraft)
def parse_recipe_text(body: DraftInput, user: User = Depends(get_current_user)) -> RecipeDraft:
    enforce_key_limit(f"recipe-parse:{user.id}", "20/3600")
    unavailable = "Локальный ИИ недоступен. Рецепт можно заполнить вручную."
    if not settings.LLM_ENABLED or settings.LLM_PROVIDER != "ollama":
        raise HTTPException(503, unavailable)
    if len(SYSTEM_PROMPT) + len(body.text) > settings.AI_MAX_PROMPT_CHARS:
        raise HTTPException(422, "Текст слишком длинный для текущих настроек ИИ.")
    client = LLMClient()
    if client.local_base_url() is None or not client.check_local_model():
        raise HTTPException(503, unavailable)
    try:
        raw = client.generate(
            body.text, system_prompt=SYSTEM_PROMPT, temperature=0, json_mode=True, local_only=True,
            ollama_options={"num_predict": 1400},
        )
    except LLMClientError:
        raise HTTPException(503, unavailable) from None
    try:
        return validated_draft(raw, body.text)
    except ValueError:
        raise HTTPException(502, "Не удалось разобрать ответ ИИ. Рецепт можно заполнить вручную.") from None
