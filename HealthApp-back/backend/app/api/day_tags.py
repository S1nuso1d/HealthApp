from datetime import date, datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, Query, status
from pydantic import BaseModel
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.models.day_tag import DAY_TAGS, DayTag
from app.models.user import User

router = APIRouter(prefix="/day-tags", tags=["Day tags"])


class DayTagBody(BaseModel):
    tag: str


class DayTagOut(BaseModel):
    day: date
    tag: str

    model_config = {"from_attributes": True}


@router.get("", response_model=list[DayTagOut], summary="Пометки дней за последние N дней")
def list_day_tags(
    days: int = Query(30, ge=1, le=365),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    since = datetime.now(timezone.utc).date() - timedelta(days=days)
    return (
        db.query(DayTag)
        .filter(DayTag.user_id == current_user.id, DayTag.day >= since)
        .order_by(DayTag.day.desc())
        .all()
    )


@router.put("/{day}", response_model=DayTagOut, summary="Пометить день (ill, travel, stress)")
def set_day_tag(
    day: date,
    body: DayTagBody,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    if body.tag not in DAY_TAGS:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
            detail=f"Допустимые пометки: {', '.join(DAY_TAGS)}",
        )
    row = db.query(DayTag).filter(DayTag.user_id == current_user.id, DayTag.day == day).first()
    if row is None:
        row = DayTag(user_id=current_user.id, day=day, tag=body.tag)
        db.add(row)
    else:
        row.tag = body.tag
    db.commit()
    db.refresh(row)
    return row


@router.delete("/{day}", summary="Снять пометку дня")
def clear_day_tag(
    day: date,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db.query(DayTag).filter(DayTag.user_id == current_user.id, DayTag.day == day).delete()
    db.commit()
    return {"message": "Пометка снята"}
