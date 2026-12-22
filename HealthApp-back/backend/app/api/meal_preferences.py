from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.db.database import get_db
from app.db.diary_lock import lock_diary_owner
from app.models.meal_preferences import MealPreferences
from app.models.user import User
from app.schemas.meal_preferences import MealPreferencesSnapshot

router = APIRouter()


@router.get("/meal-preferences", response_model=MealPreferencesSnapshot | None)
def get_meal_preferences(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    row = db.get(MealPreferences, current_user.id)
    return row.snapshot if row else None


@router.put("/meal-preferences", response_model=MealPreferencesSnapshot)
def put_meal_preferences(
    snapshot: MealPreferencesSnapshot,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    lock_diary_owner(db, current_user.id)
    row = db.get(MealPreferences, current_user.id)
    if row is None:
        row = MealPreferences(user_id=current_user.id)
        db.add(row)
    row.snapshot = snapshot.model_dump(mode="json")
    db.commit()
    return snapshot
