from fastapi import APIRouter, Depends, Query, WebSocket, WebSocketDisconnect
from sqlalchemy.orm import Session
from app.db.database import get_db
from app.models.user import User

from app.core.security import ACCESS_TOKEN_TYPE, TokenError, user_id_from_token
from app.services.realtime_manager import realtime_manager

router = APIRouter(tags=["WebSocket"])


def decode_user_id_from_token(token: str) -> int:
    """Принимает только access-токен: refresh живёт 30 дней и в query-строке опаснее."""
    try:
        return user_id_from_token(token, ACCESS_TOKEN_TYPE)
    except TokenError as exc:
        raise ValueError("Invalid token") from exc


@router.websocket("/ws")
async def websocket_endpoint(
    websocket: WebSocket,
    token: str | None = Query(None),
    db: Session = Depends(get_db),
):
    # Header is preferred. Keep the query only for already-released clients.
    authorization = websocket.headers.get("authorization")
    try:
        if authorization is not None:
            scheme, separator, supplied_token = authorization.partition(" ")
            if not separator or scheme.casefold() != "bearer" or not supplied_token:
                raise ValueError("Invalid authorization header")
            if token is not None and token != supplied_token:
                raise ValueError("Conflicting authorization")
            token = supplied_token
        if not token:
            raise ValueError("Missing access token")
        user_id = decode_user_id_from_token(token)
        user = db.query(User).filter(User.id == user_id).first()
        if user is None or user.is_active is False:
            raise ValueError("Inactive or missing account")
    except ValueError:
        await websocket.close(code=1008)
        return
    finally:
        db.close()

    await realtime_manager.connect(user_id, websocket)

    try:
        await realtime_manager.send_to_user(
            user_id,
            {
                "type": "connected",
                "message": "WebSocket подключен",
            },
        )

        while True:
            # держим соединение живым
            await websocket.receive_text()
    except WebSocketDisconnect:
        realtime_manager.disconnect(user_id, websocket)
    except Exception:
        realtime_manager.disconnect(user_id, websocket)
        try:
            await websocket.close()
        except Exception:
            pass