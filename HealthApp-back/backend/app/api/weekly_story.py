from datetime import datetime, timezone

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.models.user import User
from app.services.analytics.weekly_story import build_weekly_story
from app.services.correlation_analyzer import CorrelationAnalyzer

router = APIRouter(prefix="/analytics", tags=["Analytics"])


@router.get(
    "/weekly-story",
    summary="Итоги недели из ваших данных",
    description=(
        "Лучший день, что изменилось по сравнению с прошлой неделей, объяснение самой короткой ночи "
        "и одна проверенная закономерность с предложением, что попробовать. Без нейросети: каждая строка "
        "опирается на конкретные дни. Дни с пометкой «болею/поездка/стресс» не учитываются."
    ),
)
def weekly_story(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    rows = CorrelationAnalyzer.build_day_rows(db, current_user.id, period_days=14)
    factors = CorrelationAnalyzer.analyze_correlations(db, current_user.id, period_days=14)
    return build_weekly_story(rows, factors, datetime.now(timezone.utc).date())
