from datetime import datetime

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.models.health import PillReminder
from app.models.health_diary import MedicationIntake, SymptomEntry
from app.models.user import User
from app.schemas.health_diary import (
    MedicationIntakeCreate,
    MedicationIntakeOut,
    SymptomEntryCreate,
    SymptomEntryOut,
    SymptomEntryUpdate,
)

router = APIRouter(prefix="/health-diary", tags=["Health diary"])


@router.post(
    "/symptoms",
    response_model=SymptomEntryOut,
    status_code=status.HTTP_201_CREATED,
    summary="Записать симптом",
)
def create_symptom(
    payload: SymptomEntryCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    entry = SymptomEntry(user_id=current_user.id, **payload.model_dump())
    db.add(entry)
    db.commit()
    db.refresh(entry)
    return entry


@router.get("/symptoms", response_model=list[SymptomEntryOut], summary="История симптомов")
def list_symptoms(
    start_at: datetime | None = None,
    end_at: datetime | None = None,
    limit: int = Query(default=100, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if start_at and end_at and start_at > end_at:
        raise HTTPException(status_code=422, detail="Начало периода позже окончания")
    query = db.query(SymptomEntry).filter(SymptomEntry.user_id == current_user.id)
    if start_at:
        query = query.filter(SymptomEntry.occurred_at >= start_at)
    if end_at:
        query = query.filter(SymptomEntry.occurred_at <= end_at)
    return query.order_by(SymptomEntry.occurred_at.desc()).offset(offset).limit(limit).all()


@router.patch(
    "/symptoms/{entry_id}",
    response_model=SymptomEntryOut,
    summary="Изменить запись о симптоме",
)
def update_symptom(
    entry_id: int,
    payload: SymptomEntryUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    entry = db.query(SymptomEntry).filter(
        SymptomEntry.id == entry_id,
        SymptomEntry.user_id == current_user.id,
    ).first()
    if entry is None:
        raise HTTPException(status_code=404, detail="Запись симптома не найдена")

    changes = payload.model_dump(exclude_unset=True)
    if not changes:
        raise HTTPException(status_code=422, detail="Не переданы поля для изменения")
    if "symptom" in changes and changes["symptom"] is None:
        raise HTTPException(status_code=422, detail="Название симптома не может быть пустым")
    if "occurred_at" in changes and changes["occurred_at"] is None:
        raise HTTPException(status_code=422, detail="Укажите дату и время симптома")

    for field, value in changes.items():
        setattr(entry, field, value)
    db.commit()
    db.refresh(entry)
    return entry


@router.delete("/symptoms/{entry_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_symptom(
    entry_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    entry = db.query(SymptomEntry).filter(
        SymptomEntry.id == entry_id,
        SymptomEntry.user_id == current_user.id,
    ).first()
    if entry is None:
        raise HTTPException(status_code=404, detail="Запись симптома не найдена")
    db.delete(entry)
    db.commit()
    return None


@router.post(
    "/medication-intakes",
    response_model=MedicationIntakeOut,
    status_code=status.HTTP_201_CREATED,
    summary="Подтвердить фактический приём лекарства",
    description="Создаёт запись только после того, как пользователь подтвердил приём дозы.",
)
def create_medication_intake(
    payload: MedicationIntakeCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    values = payload.model_dump()
    reminder_id = values.get("reminder_id")
    if reminder_id is not None:
        reminder = db.query(PillReminder).filter(
            PillReminder.id == reminder_id,
            PillReminder.user_id == current_user.id,
        ).first()
        if reminder is None:
            raise HTTPException(status_code=404, detail="Напоминание о лекарстве не найдено")
        # Snapshot the linked reminder name; later edits must not rewrite history.
        # The dose may be overridden to reflect what was actually taken.
        values["medication_name"] = reminder.name
        values["dosage"] = values["dosage"] or reminder.dosage
    entry = MedicationIntake(user_id=current_user.id, **values)
    db.add(entry)
    db.commit()
    db.refresh(entry)
    return entry


@router.get(
    "/medication-intakes",
    response_model=list[MedicationIntakeOut],
    summary="История фактического приёма лекарств",
)
def list_medication_intakes(
    start_at: datetime | None = None,
    end_at: datetime | None = None,
    limit: int = Query(default=100, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if start_at and end_at and start_at > end_at:
        raise HTTPException(status_code=422, detail="Начало периода позже окончания")
    query = db.query(MedicationIntake).filter(MedicationIntake.user_id == current_user.id)
    if start_at:
        query = query.filter(MedicationIntake.taken_at >= start_at)
    if end_at:
        query = query.filter(MedicationIntake.taken_at <= end_at)
    return query.order_by(MedicationIntake.taken_at.desc()).offset(offset).limit(limit).all()


@router.delete("/medication-intakes/{entry_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_medication_intake(
    entry_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    entry = db.query(MedicationIntake).filter(
        MedicationIntake.id == entry_id,
        MedicationIntake.user_id == current_user.id,
    ).first()
    if entry is None:
        raise HTTPException(status_code=404, detail="Запись о приёме лекарства не найдена")
    db.delete(entry)
    db.commit()
    return None
