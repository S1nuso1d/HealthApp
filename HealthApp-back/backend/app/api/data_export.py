"""Экспорт данных пользователя за период.

Раньше экспорта на сервере не было вообще: клиент собирал текстовый файл из
закэшированного снимка дашборда, то есть фактически за один день. Здесь
отдаётся полная выгрузка за произвольный период — в JSON для отчётов и в CSV
для таблиц.
"""

from __future__ import annotations

import csv
import io
import hashlib
import json
import secrets
from datetime import date, datetime, time, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, Query, Request, Response, status
from fastapi.responses import StreamingResponse
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.core.rate_limit import enforce_key_limit, rate_limit
from app.db.database import get_db
from app.models.activity import ActivityRecord
from app.models.daily_health_summary import DailyHealthSummary
from app.models.hydration import HydrationRecord
from app.models.health_sample import HealthSample
from app.models.health_diary import MedicationIntake, SymptomEntry
from app.models.doctor_report_share import DoctorReportShare, DoctorReportShareAccess
from app.models.meal import MealRecord
from app.models.profile import UserProfile
from app.models.sleep import SleepRecord
from app.models.user import User
from app.models.user_state import UserState
from app.services.health_score_service import compute_period_average_scores
from app.schemas.doctor_report_share import (
    DoctorReportShareCreate,
    DoctorReportShareCreated,
    DoctorReportShareOut,
)

router = APIRouter(prefix="/export", tags=["Export"])

MAX_PERIOD_DAYS = 366


def _period_bounds(days: int) -> tuple[date, date, datetime, datetime]:
    end_date = date.today()
    start_date = end_date - timedelta(days=days - 1)
    start_dt = datetime.combine(start_date, time.min).replace(tzinfo=timezone.utc)
    end_dt = datetime.combine(end_date, time.max).replace(tzinfo=timezone.utc)
    return start_date, end_date, start_dt, end_dt


def _collect(db: Session, user_id: int, days: int) -> dict:
    start_date, end_date, start_dt, end_dt = _period_bounds(days)

    sleeps = (
        db.query(SleepRecord)
        .filter(
            SleepRecord.user_id == user_id,
            SleepRecord.sleep_start >= start_dt,
            SleepRecord.sleep_start <= end_dt,
        )
        .order_by(SleepRecord.sleep_start.asc())
        .all()
    )
    hydration = (
        db.query(HydrationRecord)
        .filter(
            HydrationRecord.user_id == user_id,
            HydrationRecord.record_time >= start_dt,
            HydrationRecord.record_time <= end_dt,
        )
        .order_by(HydrationRecord.record_time.asc())
        .all()
    )
    meals = (
        db.query(MealRecord)
        .filter(
            MealRecord.user_id == user_id,
            MealRecord.meal_time >= start_dt,
            MealRecord.meal_time <= end_dt,
        )
        .order_by(MealRecord.meal_time.asc())
        .all()
    )
    activities = (
        db.query(ActivityRecord)
        .filter(
            ActivityRecord.user_id == user_id,
            ActivityRecord.start_time >= start_dt,
            ActivityRecord.start_time <= end_dt,
        )
        .order_by(ActivityRecord.start_time.asc())
        .all()
    )
    states = (
        db.query(UserState)
        .filter(
            UserState.user_id == user_id,
            UserState.record_time >= start_dt,
            UserState.record_time <= end_dt,
        )
        .order_by(UserState.record_time.asc())
        .all()
    )
    summaries = (
        db.query(DailyHealthSummary)
        .filter(
            DailyHealthSummary.user_id == user_id,
            DailyHealthSummary.summary_date >= start_date,
            DailyHealthSummary.summary_date <= end_date,
        )
        .order_by(DailyHealthSummary.summary_date.asc())
        .all()
    )
    profile = db.query(UserProfile).filter(UserProfile.user_id == user_id).first()

    return {
        "start_date": start_date,
        "end_date": end_date,
        "profile": profile,
        "sleeps": sleeps,
        "hydration": hydration,
        "meals": meals,
        "activities": activities,
        "states": states,
        "summaries": summaries,
    }


@router.get(
    "/report",
    summary="Выгрузка данных за период в JSON",
    description=(
        "Полная выгрузка дневника, дневных сводок и средних баллов за период. "
        "Используется приложением для построения PDF-отчёта."
    ),
)
def export_report(
    days: int = Query(default=30, ge=1, le=MAX_PERIOD_DAYS, description="Период в днях"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    # Выгрузка собирает всю историю здоровья: ограничиваем частоту (украденный токен не должен быстро «выкачать» всё)
    enforce_key_limit(f"export:{current_user.id}", "10/3600")
    data = _collect(db, current_user.id, days)
    profile = data["profile"]

    scores = compute_period_average_scores(
        db=db,
        user_id=current_user.id,
        start_date=data["start_date"],
        end_date=data["end_date"],
    )

    return {
        "meta": {
            "generated_at": datetime.now(timezone.utc),
            "start_date": data["start_date"],
            "end_date": data["end_date"],
            "period_days": days,
        },
        "profile": None
        if profile is None
        else {
            "age": profile.age,
            "sex": profile.sex,
            "height_cm": profile.height_cm,
            "weight_kg": profile.weight_kg,
            "goal": profile.goal,
            "target_sleep_hours": profile.target_sleep_hours,
            "target_water_ml": profile.target_water_ml,
            "target_steps": profile.target_steps,
            "target_daily_calories": profile.target_daily_calories,
        },
        "scores": scores,
        "daily": [
            {
                "date": s.summary_date,
                "sleep_hours": s.total_sleep_hours,
                "water_ml": s.total_water_ml,
                "calories": s.total_calories,
                "caffeine_mg": s.total_caffeine_mg,
                "steps": s.total_steps,
                "active_minutes": s.total_active_minutes,
                "workouts": s.workouts_count,
                "state_score": s.total_state_score,
            }
            for s in data["summaries"]
        ],
        "sleeps": [
            {
                "sleep_start": s.sleep_start,
                "sleep_end": s.sleep_end,
                "duration_hours": s.duration_hours,
                "quality_score": s.quality_score,
                "deep_sleep_minutes": s.deep_sleep_minutes,
                "rem_sleep_minutes": s.rem_sleep_minutes,
                "source": s.source,
            }
            for s in data["sleeps"]
        ],
        "hydration": [
            {
                "record_time": h.record_time,
                "amount_ml": h.amount_ml,
                "drink_type": h.drink_type,
                "source": h.source,
            }
            for h in data["hydration"]
        ],
        "meals": [
            {
                "meal_time": m.meal_time,
                "meal_type": m.meal_type,
                "name": m.name,
                "calories": m.calories,
                "protein_g": m.protein_g,
                "fat_g": m.fat_g,
                "carbs_g": m.carbs_g,
            }
            for m in data["meals"]
        ],
        "activities": [
            {
                "start_time": a.start_time,
                "activity_type": a.activity_type,
                "duration_minutes": a.duration_minutes,
                "steps": a.steps,
                "distance_km": a.distance_km,
                "calories_burned": a.calories_burned,
                "avg_heart_rate": a.avg_heart_rate,
                "source": a.source,
            }
            for a in data["activities"]
        ],
        "states": [
            {
                "record_time": st.record_time,
                "mood": st.mood,
                "energy": st.energy,
                "stress": st.stress,
                "focus": st.focus,
                "wellbeing": st.wellbeing,
            }
            for st in data["states"]
        ],
    }


@router.get(
    "/csv",
    summary="Выгрузка дневных сводок за период в CSV",
    description="Одна строка на день — формат, который открывается в Excel и Google Sheets.",
)
def export_csv(
    days: int = Query(default=90, ge=1, le=MAX_PERIOD_DAYS, description="Период в днях"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    # Выгрузка собирает всю историю здоровья: ограничиваем частоту (украденный токен не должен быстро «выкачать» всё)
    enforce_key_limit(f"export:{current_user.id}", "10/3600")
    data = _collect(db, current_user.id, days)

    buffer = io.StringIO()
    # Разделитель «;» — Excel с русской локалью иначе кладёт всю строку в одну ячейку.
    writer = csv.writer(buffer, delimiter=";", lineterminator="\n")
    writer.writerow(
        [
            "date",
            "sleep_hours",
            "water_ml",
            "calories",
            "caffeine_mg",
            "steps",
            "active_minutes",
            "workouts",
            "state_score",
        ]
    )
    for s in data["summaries"]:
        writer.writerow(
            [
                s.summary_date.isoformat(),
                round(s.total_sleep_hours or 0, 2),
                int(s.total_water_ml or 0),
                round(s.total_calories or 0, 1),
                round(s.total_caffeine_mg or 0, 1),
                int(s.total_steps or 0),
                int(s.total_active_minutes or 0),
                int(s.workouts_count or 0),
                "" if s.total_state_score is None else round(s.total_state_score, 1),
            ]
        )

    filename = f"healthapp_{data['start_date']}_{data['end_date']}.csv"
    # BOM нужен, чтобы Excel распознал UTF-8 и не ломал кириллицу.
    payload = "\ufeff" + buffer.getvalue()
    return StreamingResponse(
        io.BytesIO(payload.encode("utf-8")),
        media_type="text/csv; charset=utf-8",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )


DOCTOR_REPORT_METRICS = {
    "sleep",
    "hydration",
    "nutrition",
    "activity",
    "state",
    "measurements",
    "symptoms",
    "medication_intakes",
}


def _build_doctor_report(
    start_date: date,
    end_date: date,
    selected: set[str],
    current_user: User,
    db: Session,
) -> dict:
    period_days = (end_date - start_date).days + 1
    start_dt = datetime.combine(start_date, time.min).replace(tzinfo=timezone.utc)
    end_dt = datetime.combine(end_date, time.max).replace(tzinfo=timezone.utc)
    report_data = {}

    if "sleep" in selected:
        rows = (
            db.query(SleepRecord)
            .filter(
                SleepRecord.user_id == current_user.id,
                SleepRecord.sleep_start >= start_dt,
                SleepRecord.sleep_start <= end_dt,
            )
            .order_by(SleepRecord.sleep_start.asc())
            .all()
        )
        report_data["sleep"] = [
            {
                "started_at": row.sleep_start,
                "ended_at": row.sleep_end,
                "duration_hours": row.duration_hours,
                "quality_score": row.quality_score,
                "deep_sleep_minutes": row.deep_sleep_minutes,
                "rem_sleep_minutes": row.rem_sleep_minutes,
                "source": row.source,
            }
            for row in rows
        ]

    if "hydration" in selected:
        rows = (
            db.query(HydrationRecord)
            .filter(
                HydrationRecord.user_id == current_user.id,
                HydrationRecord.record_time >= start_dt,
                HydrationRecord.record_time <= end_dt,
            )
            .order_by(HydrationRecord.record_time.asc())
            .all()
        )
        report_data["hydration"] = [
            {
                "recorded_at": row.record_time,
                "amount_ml": row.amount_ml,
                "drink_type": row.drink_type,
                "source": row.source,
            }
            for row in rows
        ]

    if "nutrition" in selected:
        rows = (
            db.query(MealRecord)
            .filter(
                MealRecord.user_id == current_user.id,
                MealRecord.meal_time >= start_dt,
                MealRecord.meal_time <= end_dt,
            )
            .order_by(MealRecord.meal_time.asc())
            .all()
        )
        report_data["nutrition"] = [
            {
                "recorded_at": row.meal_time,
                "meal_type": row.meal_type,
                "name": row.name,
                "calories": row.calories,
                "protein_g": row.protein_g,
                "fat_g": row.fat_g,
                "carbs_g": row.carbs_g,
            }
            for row in rows
        ]

    if "activity" in selected:
        rows = (
            db.query(ActivityRecord)
            .filter(
                ActivityRecord.user_id == current_user.id,
                ActivityRecord.start_time >= start_dt,
                ActivityRecord.start_time <= end_dt,
            )
            .order_by(ActivityRecord.start_time.asc())
            .all()
        )
        report_data["activity"] = [
            {
                "started_at": row.start_time,
                "ended_at": row.end_time,
                "activity_type": row.activity_type,
                "duration_minutes": row.duration_minutes,
                "steps": row.steps,
                "distance_km": row.distance_km,
                "calories_burned": row.calories_burned,
                "average_heart_rate": row.avg_heart_rate,
                "source": row.source,
            }
            for row in rows
        ]

    if "state" in selected:
        rows = (
            db.query(UserState)
            .filter(
                UserState.user_id == current_user.id,
                UserState.record_time >= start_dt,
                UserState.record_time <= end_dt,
            )
            .order_by(UserState.record_time.asc())
            .all()
        )
        report_data["state"] = [
            {
                "recorded_at": row.record_time,
                "mood": row.mood,
                "energy": row.energy,
                "stress": row.stress,
                "focus": row.focus,
                "wellbeing": row.wellbeing,
                "notes": row.notes,
            }
            for row in rows
        ]

    if "symptoms" in selected:
        rows = (
            db.query(SymptomEntry)
            .filter(
                SymptomEntry.user_id == current_user.id,
                SymptomEntry.occurred_at >= start_dt,
                SymptomEntry.occurred_at <= end_dt,
            )
            .order_by(SymptomEntry.occurred_at.asc())
            .all()
        )
        report_data["symptoms"] = [
            {
                "recorded_at": row.occurred_at,
                "symptom": row.symptom,
                "severity": row.severity,
                "notes": row.notes,
            }
            for row in rows
        ]

    if "medication_intakes" in selected:
        rows = (
            db.query(MedicationIntake)
            .filter(
                MedicationIntake.user_id == current_user.id,
                MedicationIntake.taken_at >= start_dt,
                MedicationIntake.taken_at <= end_dt,
            )
            .order_by(MedicationIntake.taken_at.asc())
            .all()
        )
        report_data["medication_intakes"] = [
            {
                "recorded_at": row.taken_at,
                "medication_name": row.medication_name,
                "dosage": row.dosage,
                "notes": row.notes,
            }
            for row in rows
        ]

    if "measurements" in selected:
        rows = (
            db.query(HealthSample)
            .filter(
                HealthSample.user_id == current_user.id,
                HealthSample.recorded_at >= start_dt,
                HealthSample.recorded_at <= end_dt,
            )
            .order_by(HealthSample.recorded_at.asc())
            .all()
        )
        report_data["measurements"] = [
            {
                "recorded_at": row.recorded_at,
                "period_end": row.period_end,
                "metric": row.metric,
                "value1": row.value1,
                "value2": row.value2,
                "text_value": row.text_value,
                "source": row.source,
            }
            for row in rows
        ]

    return {
        "meta": {
            "generated_at": datetime.now(timezone.utc),
            "start_date": start_date,
            "end_date": end_date,
            "period_days": period_days,
        },
        "selected_metrics": sorted(selected),
        "data": report_data,
        "disclaimer": (
            "Отчёт содержит записи, сохранённые в HealthApp, и не является "
            "медицинским заключением. Отсутствие записи не означает нулевое значение."
        ),
    }

@router.get(
    "/doctor-report",
    summary="Данные для медицинского отчёта за произвольный период",
    description=(
        "Возвращает только выбранные категории фактически сохранённых записей. "
        "Отсутствующие измерения не заменяются нулевыми значениями."
    ),
)
def export_doctor_report(
    start_date: date,
    end_date: date,
    metrics: str = Query(
        default="sleep,hydration,nutrition,activity,state,measurements,symptoms,medication_intakes",
        description="Категории через запятую: sleep, hydration, nutrition, activity, state, measurements, symptoms, medication_intakes",
    ),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if start_date > end_date:
        raise HTTPException(status_code=422, detail="Дата начала позже даты окончания")

    today = datetime.now(timezone.utc).date()
    if end_date > today:
        raise HTTPException(status_code=422, detail="Дата окончания не может быть в будущем")

    period_days = (end_date - start_date).days + 1
    if period_days > MAX_PERIOD_DAYS:
        raise HTTPException(
            status_code=422,
            detail=f"Максимальный период отчёта — {MAX_PERIOD_DAYS} дней",
        )

    selected = {item.strip().lower() for item in metrics.split(",") if item.strip()}
    unknown = selected - DOCTOR_REPORT_METRICS
    if not selected or unknown:
        raise HTTPException(
            status_code=422,
            detail={
                "message": "Передан неизвестный или пустой набор показателей",
                "allowed_metrics": sorted(DOCTOR_REPORT_METRICS),
                "unknown_metrics": sorted(unknown),
            },
        )

    enforce_key_limit(f"export:{current_user.id}", "10/3600")
    return _build_doctor_report(start_date, end_date, selected, current_user, db)


def _utc_datetime(value: datetime) -> datetime:
    """SQLite may return naive datetimes for timezone-aware columns."""
    if value.tzinfo is None:
        return value.replace(tzinfo=timezone.utc)
    return value.astimezone(timezone.utc)


def _share_is_active(share: DoctorReportShare, now: datetime) -> bool:
    return share.revoked_at is None and _utc_datetime(share.expires_at) > now


@router.post(
    "/doctor-report/shares",
    response_model=DoctorReportShareCreated,
    status_code=status.HTTP_201_CREATED,
    summary="Создать временную ссылку на медицинский отчёт",
)
def create_doctor_report_share(
    payload: DoctorReportShareCreate,
    request: Request,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if payload.start_date > payload.end_date:
        raise HTTPException(status_code=422, detail="Дата начала позже даты окончания")
    enforce_key_limit(f"doctor-report-share-create:{current_user.id}", "10/3600")
    today = datetime.now(timezone.utc).date()
    if payload.end_date > today:
        raise HTTPException(status_code=422, detail="Дата окончания не может быть в будущем")
    period_days = (payload.end_date - payload.start_date).days + 1
    if period_days > MAX_PERIOD_DAYS:
        raise HTTPException(status_code=422, detail=f"Максимальный период отчёта — {MAX_PERIOD_DAYS} дней")

    selected = {item.strip().lower() for item in payload.metrics if item.strip()}
    unknown = selected - DOCTOR_REPORT_METRICS
    if not selected or unknown:
        raise HTTPException(
            status_code=422,
            detail={
                "message": "Передан неизвестный или пустой набор показателей",
                "allowed_metrics": sorted(DOCTOR_REPORT_METRICS),
                "unknown_metrics": sorted(unknown),
            },
        )

    raw_token = secrets.token_urlsafe(32)
    token_hash = hashlib.sha256(raw_token.encode("utf-8")).hexdigest()
    now = datetime.now(timezone.utc)
    expires_at = now + timedelta(hours=payload.expires_in_hours)
    share = DoctorReportShare(
        user_id=current_user.id,
        token_hash=token_hash,
        start_date=payload.start_date,
        end_date=payload.end_date,
        metrics=json.dumps(sorted(selected)),
        expires_at=expires_at,
    )
    db.add(share)
    db.commit()
    db.refresh(share)

    share_url = str(request.url_for("get_shared_doctor_report", token=raw_token))
    return DoctorReportShareCreated(
        id=share.id,
        share_url=share_url,
        start_date=share.start_date,
        end_date=share.end_date,
        metrics=sorted(selected),
        expires_at=expires_at,
    )


@router.get(
    "/doctor-report/shares",
    response_model=list[DoctorReportShareOut],
    summary="Список созданных ссылок на медицинские отчёты",
)
def list_doctor_report_shares(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    now = datetime.now(timezone.utc)
    shares = (
        db.query(DoctorReportShare)
        .filter(DoctorReportShare.user_id == current_user.id)
        .order_by(DoctorReportShare.created_at.desc())
        .limit(100)
        .all()
    )
    return [
        DoctorReportShareOut(
            id=share.id,
            start_date=share.start_date,
            end_date=share.end_date,
            metrics=json.loads(share.metrics),
            created_at=share.created_at,
            expires_at=share.expires_at,
            revoked_at=share.revoked_at,
            is_active=_share_is_active(share, now),
        )
        for share in shares
    ]


@router.delete(
    "/doctor-report/shares/{share_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Отозвать ссылку на медицинский отчёт",
)
def revoke_doctor_report_share(
    share_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    share = db.query(DoctorReportShare).filter(
        DoctorReportShare.id == share_id,
        DoctorReportShare.user_id == current_user.id,
    ).first()
    if share is None:
        raise HTTPException(status_code=404, detail="Ссылка не найдена")
    if share.revoked_at is None:
        share.revoked_at = datetime.now(timezone.utc)
        db.commit()
    return None


@router.get(
    "/doctor-report/shared/{token}",
    name="get_shared_doctor_report",
    summary="Открыть медицинский отчёт по временной ссылке",
    dependencies=[Depends(rate_limit("doctor_report_share", "20/60"))],
)
def get_shared_doctor_report(
    token: str,
    request: Request,
    response: Response,
    db: Session = Depends(get_db),
):
    response.headers["Cache-Control"] = "no-store, private"
    response.headers["Pragma"] = "no-cache"
    response.headers["Referrer-Policy"] = "no-referrer"
    response.headers["X-Robots-Tag"] = "noindex, nofollow"
    token_hash = hashlib.sha256(token.encode("utf-8")).hexdigest()
    share = db.query(DoctorReportShare).filter(
        DoctorReportShare.token_hash == token_hash,
    ).first()
    if share is None:
        # Do not reveal whether an unknown token ever existed.
        raise HTTPException(status_code=404, detail="Ссылка недействительна или срок её действия истёк")

    enforce_key_limit(f"doctor-report-share:{share.id}", "30/3600")
    now = datetime.now(timezone.utc)
    if share.revoked_at is not None:
        outcome = "revoked"
    elif _utc_datetime(share.expires_at) <= now:
        outcome = "expired"
    else:
        outcome = "allowed"

    db.add(
        DoctorReportShareAccess(
            share_id=share.id,
            outcome=outcome,
            client_ip=request.client.host if request.client else None,
            user_agent=request.headers.get("user-agent", "")[:255] or None,
        )
    )
    db.commit()

    if outcome != "allowed":
        raise HTTPException(status_code=404, detail="Ссылка недействительна или срок её действия истёк")

    owner = db.query(User).filter(User.id == share.user_id).first()
    if owner is None:
        raise HTTPException(status_code=404, detail="Ссылка недействительна или срок её действия истёк")

    selected = json.loads(share.metrics)
    return _build_doctor_report(share.start_date, share.end_date, set(selected), owner, db)
