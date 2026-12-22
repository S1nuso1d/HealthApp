import json
from datetime import date, datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.models.analysis_run import AnalysisRun
from app.models.daily_health_summary import DailyHealthSummary
from app.models.insight import Insight
from app.models.saved_recommendation import SavedRecommendation
from app.models.user import User
from app.recommendations.recommendation_engine import RecommendationEngine
from app.schemas.analysis_run import AnalysisRunResponse
from app.services.analytics.user_trends_service import compute_user_trends
from app.schemas.analytics import (
    AnalyticsEvidence,
    AnalyticsMeta,
    AnalyticsResponse,
    AnalyticsSummary,
    InsightItem,
    RecommendationItem,
)
from app.services.analysis_run_service import AnalysisRunService
from app.services.analytics.analytics_compare_service import AnalysisComparisonError, compare_analysis_runs
from app.services.analytics.daily_summary_service import DailySummaryService
from app.services.analytics.insight_service import InsightService
from app.services.health_score_service import compute_period_average_scores
from app.services.influence_factors_service import build_influence_factors
from app.services.smart_trigger_service import generate_smart_triggers_and_reminders

router = APIRouter(prefix="/analytics", tags=["Analytics"])


def parse_evidence(item: Insight) -> list[AnalyticsEvidence]:
    if not item.evidence_json:
        return []

    try:
        raw = json.loads(item.evidence_json)
        return [AnalyticsEvidence(**entry) for entry in raw]
    except Exception:
        return []


def build_insight_items(db_insights: list[Insight]) -> list[InsightItem]:
    results: list[InsightItem] = []

    for item in db_insights:
        results.append(
            InsightItem(
                category=item.category,
                title=item.title,
                description=item.description,
                confidence=item.confidence,
                impact=item.impact,
                severity=item.severity,
                evidence=parse_evidence(item),
            )
        )

    return results


def calculate_scores(
    db: Session,
    user_id: int,
    start_date: date,
    end_date: date,
    summaries: list[DailyHealthSummary],
) -> dict[str, int]:
    """Баллы за период.

    Единственный источник формул — `health_score_service`. Раньше здесь лежала
    своя копия, и балл питания считался по кофеину, а на дашборде — по калориям
    относительно цели: один и тот же показатель показывал разные числа.
    Параметр `summaries` больше не нужен для расчёта и оставлен для совместимости
    вызовов, которые уже загрузили сводки.
    """
    return compute_period_average_scores(
        db=db,
        user_id=user_id,
        start_date=start_date,
        end_date=end_date,
    )


@router.post(
    "/rebuild",
    response_model=AnalysisRunResponse,
    summary="Пересчитать аналитику пользователя",
    description="Пересчитывает summary, insights, recommendations, smart triggers и сохраняет историю запуска."
)
def rebuild_my_analytics(
    days: int = Query(default=7, ge=3, le=60, description="Количество дней для пересчета"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    summaries = DailySummaryService.rebuild_summaries_for_last_days(
        db=db,
        user_id=current_user.id,
        days=days
    )

    insights = InsightService.rebuild_insights_for_user(
        db=db,
        user_id=current_user.id,
        window_days=days
    )

    recommendations = RecommendationEngine.generate_recommendations(
        db=db,
        user_id=current_user.id,
    )

    smart_result = generate_smart_triggers_and_reminders(
        db=db,
        user_id=current_user.id,
        period_days=days,
    )

    end_date = date.today()
    start_date = end_date - timedelta(days=days - 1)

    scores = calculate_scores(
        db=db,
        user_id=current_user.id,
        start_date=start_date,
        end_date=end_date,
        summaries=summaries,
    )

    run = AnalysisRunService.create_run(
        db=db,
        user_id=current_user.id,
        period_days=days,
        summaries_count=len(summaries),
        insights_count=len(insights),
        recommendations_count=len(recommendations),
        smart_triggers_count=int(smart_result.get("triggers_created", 0)),
        health_score=scores["health_score"],
        sleep_score=scores["sleep_score"],
        hydration_score=scores["hydration_score"],
        activity_score=scores["activity_score"],
        nutrition_score=scores["nutrition_score"],
        state_score=scores["state_score"],
        status="completed",
    )

    return run


@router.get(
    "/overview",
    response_model=AnalyticsResponse,
    summary="Получить общую аналитику пользователя",
    description="Сводка и покрытие выбранного периода; сохранённые инсайты и рекомендации не ограничены этим окном.",
)
def get_analytics_overview(
    days: int = Query(default=7, ge=3, le=60, description="Период анализа в днях"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    end_date = date.today()
    start_date = end_date - timedelta(days=days - 1)

    summaries = (
        db.query(DailyHealthSummary)
        .filter(
            DailyHealthSummary.user_id == current_user.id,
            DailyHealthSummary.summary_date >= start_date,
            DailyHealthSummary.summary_date <= end_date
        )
        .order_by(DailyHealthSummary.summary_date.asc())
        .all()
    )

    db_insights = (
        db.query(Insight)
        .filter(Insight.user_id == current_user.id)
        .order_by(Insight.created_at.desc())
        .all()
    )

    trends = compute_user_trends(db=db, user_id=current_user.id, days=days, overview_end_date=end_date)
    data_points = trends.days_with_data
    has_enough_data = data_points >= 3

    scores = calculate_scores(
        db=db,
        user_id=current_user.id,
        start_date=start_date,
        end_date=end_date,
        summaries=summaries,
    )

    insight_items = build_insight_items(db_insights)
    recommendation_items = RecommendationEngine.generate_recommendations(
        db=db,
        user_id=current_user.id,
    )

    message = None
    if not has_enough_data:
        message = "Пока данных мало для уверенного персонального анализа. Добавь еще несколько дней записей."

    return AnalyticsResponse(
        meta=AnalyticsMeta(
            generated_at=datetime.now(timezone.utc),
            start_date=start_date,
            end_date=end_date,
            data_points=data_points,
            has_enough_data=has_enough_data,
            message=message,
        ),
        summary=AnalyticsSummary(
            period_days=days,
            health_score=scores["health_score"],
            sleep_score=scores["sleep_score"],
            hydration_score=scores["hydration_score"],
            activity_score=scores["activity_score"],
            nutrition_score=scores["nutrition_score"],
            state_score=scores["state_score"],
        ),
        insights=insight_items,
        recommendations=recommendation_items,
        trends=trends,
    )


@router.get(
    "/insights",
    response_model=list[InsightItem],
    summary="Получить инсайты пользователя",
    description="Возвращает найденные аналитические инсайты пользователя."
)
def get_insights(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    db_insights = (
        db.query(Insight)
        .filter(Insight.user_id == current_user.id)
        .order_by(Insight.created_at.desc())
        .all()
    )
    return build_insight_items(db_insights)


@router.get(
    "/recommendations",
    response_model=list[RecommendationItem],
    summary="Получить рекомендации пользователя",
    description="Возвращает рекомендации, построенные на основе инсайтов."
)
def get_recommendations(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    return RecommendationEngine.generate_recommendations(
        db=db,
        user_id=current_user.id,
    )


@router.get(
    "/runs",
    response_model=list[AnalysisRunResponse],
    summary="Получить историю аналитических запусков",
    description="Возвращает историю последних запусков аналитики пользователя."
)
def get_analysis_runs(
    limit: int = Query(default=20, ge=1, le=100, description="Количество записей"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    return AnalysisRunService.get_runs_for_user(
        db=db,
        user_id=current_user.id,
        limit=limit,
    )


@router.get(
    "/influence-factors",
    summary="Что влияет на твоё самочувствие",
    description=(
        "Найденные закономерности в виде факторов влияния: сила связи, на что влияет "
        "и сравнение «в дни с фактором» против «в дни без него»."
    ),
)
def get_influence_factors(
    days: int = Query(default=14, ge=7, le=90, description="Окно анализа в днях"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    return build_influence_factors(db=db, user_id=current_user.id, period_days=days)


def _run_or_404(db: Session, user_id: int, run_id: int) -> AnalysisRun:
    run = (
        db.query(AnalysisRun)
        .filter(AnalysisRun.id == run_id, AnalysisRun.user_id == user_id)
        .first()
    )
    if run is None:
        raise HTTPException(status_code=404, detail="Запуск аналитики не найден")
    return run


def _items_for_run(db: Session, user_id: int, run_id: int) -> list[SavedRecommendation]:
    return (
        db.query(SavedRecommendation)
        .filter(
            SavedRecommendation.user_id == user_id,
            SavedRecommendation.analysis_run_id == run_id,
        )
        .all()
    )


@router.get(
    "/compare",
    summary="Сравнить два запуска аналитики",
    description=(
        "Показывает, что изменилось между двумя пересчётами: дельты по баллам, "
        "какие рекомендации ушли, появились или остались. "
        "Без параметров сравниваются два последних запуска."
    ),
)
def compare_runs(
    previous_run_id: int | None = Query(default=None, description="ID более раннего запуска"),
    current_run_id: int | None = Query(default=None, description="ID более позднего запуска"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if (previous_run_id is None) != (current_run_id is None):
        raise HTTPException(422, "Для сравнения укажите оба запуска или не указывайте ни одного.")
    if previous_run_id is None and current_run_id is None:
        recent = (
            db.query(AnalysisRun)
            .filter(AnalysisRun.user_id == current_user.id)
            # id как второй ключ: два пересчёта подряд получают одинаковый
            # created_at (в SQLite точность до секунды), и без него порядок
            # последних запусков не определён.
            .order_by(AnalysisRun.created_at.desc(), AnalysisRun.id.desc())
            .limit(2)
            .all()
        )
        if len(recent) < 2:
            raise HTTPException(
                status_code=409,
                detail="Нужно минимум два пересчёта аналитики, чтобы было что сравнивать",
            )
        current_run, previous_run = recent[0], recent[1]
    else:
        previous_run = _run_or_404(db, current_user.id, previous_run_id)
        current_run = _run_or_404(db, current_user.id, current_run_id)

    try:
        return compare_analysis_runs(
            previous_run=previous_run,
            current_run=current_run,
            previous_items=_items_for_run(db, current_user.id, previous_run.id),
            current_items=_items_for_run(db, current_user.id, current_run.id),
        )
    except AnalysisComparisonError as exc:
        if exc.reason == "invalid_order":
            raise HTTPException(422, "Предыдущий запуск должен быть раньше текущего.") from None
        raise HTTPException(409, "В одном из запусков недостаточно сохранённых данных для сравнения.") from None


@router.get(
    "/saved-recommendations",
    summary="Сохранённые рекомендации",
    description="Рекомендации, сохранённые при пересчёте аналитики, с их статусом.",
)
def get_saved_recommendations(
    status_filter: str | None = Query(
        default=None,
        alias="status",
        description="Фильтр по статусу: new, read, resolved",
    ),
    limit: int = Query(default=50, ge=1, le=200),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    query = db.query(SavedRecommendation).filter(
        SavedRecommendation.user_id == current_user.id
    )
    if status_filter:
        query = query.filter(SavedRecommendation.status == status_filter)

    items = query.order_by(SavedRecommendation.created_at.desc()).limit(limit).all()
    return [
        {
            "id": item.id,
            "analysis_run_id": item.analysis_run_id,
            "category": item.category,
            "title": item.title,
            "description": item.description,
            "priority": item.priority,
            "confidence": item.confidence,
            "action": item.action,
            "related_insight_title": item.related_insight_title,
            "status": item.status,
            "created_at": item.created_at,
        }
        for item in items
    ]


@router.patch(
    "/saved-recommendations/{recommendation_id}",
    summary="Изменить статус сохранённой рекомендации",
)
def update_saved_recommendation_status(
    recommendation_id: int,
    new_status: str = Query(alias="status", description="new, read, resolved или dismissed"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    allowed = {"new", "read", "resolved", "dismissed"}
    if new_status not in allowed:
        raise HTTPException(
            status_code=422,
            detail=f"Статус должен быть одним из: {', '.join(sorted(allowed))}",
        )

    item = (
        db.query(SavedRecommendation)
        .filter(
            SavedRecommendation.id == recommendation_id,
            SavedRecommendation.user_id == current_user.id,
        )
        .first()
    )
    if item is None:
        raise HTTPException(status_code=404, detail="Рекомендация не найдена")

    item.status = new_status
    db.commit()
    return {"id": item.id, "status": item.status}


@router.get(
    "/tonight-risk",
    summary="Риск сна сегодня вечером",
    description="Один рычаг по записям за сегодня: поздняя еда, кофеин, тренировка, питьё.",
)
def get_tonight_risk(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from app.services.tonight_risk_service import build_tonight_risk

    return build_tonight_risk(db=db, user_id=current_user.id)


@router.get(
    "/circadian",
    summary="Обычное время сна и связь ужина со сном",
)
def get_circadian_profile(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from app.services.circadian_service import build_circadian

    return build_circadian(db=db, user_id=current_user.id)


@router.get(
    "/experiments",
    summary="Эксперименты с привычками",
)
def list_habit_experiments(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from app.services.habit_experiment_service import get_active_experiment, list_experiments

    return {
        "active": get_active_experiment(db, current_user.id),
        "items": list_experiments(db, current_user.id),
    }


@router.post(
    "/experiments",
    summary="Начать 7-дневный эксперимент",
)
def start_habit_experiment(
    factor_id: str = Query(..., description="id фактора, например late_caffeine_sleep_impact"),
    title: str | None = Query(default=None),
    action: str | None = Query(default=None),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from app.services.habit_experiment_service import start_experiment

    return start_experiment(
        db=db,
        user_id=current_user.id,
        factor_id=factor_id,
        title=title,
        action=action,
    )


@router.post(
    "/experiments/{experiment_id}/cancel",
    summary="Остановить эксперимент",
)
def cancel_habit_experiment(
    experiment_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from app.services.habit_experiment_service import cancel_experiment

    result = cancel_experiment(db, current_user.id, experiment_id)
    if not result:
        raise HTTPException(status_code=404, detail="Эксперимент не найден")
    return result