from typing import Literal

from pydantic import BaseModel, Field


class RecommendationEvidence(BaseModel):
    metric: str
    label: str
    value: float = Field(allow_inf_nan=False)
    unit: str


class RecommendationExplanation(BaseModel):
    source: Literal["diary_analytics"] = "diary_analytics"
    window_days: int = Field(ge=1, le=30)
    evidence: list[RecommendationEvidence]
