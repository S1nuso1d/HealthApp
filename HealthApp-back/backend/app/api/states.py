from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, status
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.api.idempotency import IdempotencyGuard
from app.api.pagination import Page, page_params
from app.db.database import get_db
from app.models.user import User
from app.models.user_state import UserState
from app.schemas.user_state import UserStateCreate, UserStateResponse
from app.services.analytics_sync import rebuild_user_analytics
from app.services.realtime_manager import realtime_manager
from app.services.smart_trigger_service import generate_smart_triggers_and_reminders

router = APIRouter(prefix="/states", tags=["User States"])


@router.post(
    "/",
    response_model=UserStateResponse,
    summary="Добавить запись состояния",
    description="Создает новую запись субъективного состояния пользователя.",
    response_description="Созданная запись состояния"
)
def create_user_state(
    state_data: UserStateCreate,
    background_tasks: BackgroundTasks,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
    guard: IdempotencyGuard = Depends(),
):
    new_state = UserState(
        user_id=current_user.id,
        mood=state_data.mood,
        energy=state_data.energy,
        stress=state_data.stress,
        focus=state_data.focus,
        wellbeing=state_data.wellbeing,
        record_time=state_data.record_time,
        notes=state_data.notes,
    )

    result = guard.save(new_state, UserStateResponse)

    rebuild_user_analytics(db, current_user.id, days=7)
    generate_smart_triggers_and_reminders(db, current_user.id, period_days=7)

    background_tasks.add_task(
        realtime_manager.broadcast_user_update,
        current_user.id,
        "state",
        "Обновлены данные состояния",
    )

    return result


@router.get(
    "/",
    response_model=list[UserStateResponse],
    summary="Получить все мои записи состояния",
    description="Возвращает список всех записей состояния текущего пользователя.",
    response_description="Список записей состояния"
)
def get_user_states(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
    page: Page = Depends(page_params()),
):
    return page.apply(
        db.query(UserState)
        .filter(UserState.user_id == current_user.id)
        .order_by(UserState.record_time.desc())
    )


@router.get(
    "/{state_id}",
    response_model=UserStateResponse,
    summary="Получить запись состояния по ID",
    description="Возвращает одну запись состояния пользователя по её ID.",
    response_description="Запись состояния"
)
def get_user_state(
    state_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    state = (
        db.query(UserState)
        .filter(
            UserState.id == state_id,
            UserState.user_id == current_user.id
        )
        .first()
    )

    if not state:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Запись состояния не найдена"
        )

    return state


@router.put("/{state_id}", response_model=UserStateResponse)
def update_user_state(
    state_id: int,
    state_data: UserStateCreate,
    background_tasks: BackgroundTasks,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
    guard: IdempotencyGuard = Depends(),
):
    state = get_user_state(state_id, current_user, db)
    guard.check_revision(state)
    for field, value in state_data.model_dump().items():
        setattr(state, field, value)
    result = guard.save(state, UserStateResponse)
    rebuild_user_analytics(db, current_user.id, days=7)
    generate_smart_triggers_and_reminders(db, current_user.id, period_days=7)
    background_tasks.add_task(
        realtime_manager.broadcast_user_update, current_user.id, "state", "Обновлены данные состояния"
    )
    return result


@router.delete(
    "/{state_id}",
    summary="Удалить запись состояния",
    description="Удаляет запись состояния пользователя по её ID.",
    response_description="Сообщение об успешном удалении"
)
def delete_user_state(
    state_id: int,
    background_tasks: BackgroundTasks,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
    guard: IdempotencyGuard = Depends(),
):
    state = (
        db.query(UserState)
        .filter(
            UserState.id == state_id,
            UserState.user_id == current_user.id
        )
        .first()
    )

    if not state:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Запись состояния не найдена"
        )

    result = guard.delete(state, "Запись состояния удалена")

    rebuild_user_analytics(db, current_user.id, days=7)
    generate_smart_triggers_and_reminders(db, current_user.id, period_days=7)

    background_tasks.add_task(
        realtime_manager.broadcast_user_update,
        current_user.id,
        "state",
        "Удалена запись состояния",
    )

    return result
