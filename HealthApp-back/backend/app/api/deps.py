import re

from fastapi import Depends, HTTPException, Request, status
from fastapi.security import OAuth2PasswordBearer
from sqlalchemy.orm import Session

from app.core.security import ACCESS_TOKEN_TYPE, TokenError, decode_token
from app.db.database import get_db
from app.models.user import User

oauth2_scheme = OAuth2PasswordBearer(tokenUrl="/auth/login")


def get_current_user(
    request: Request,
    token: str = Depends(oauth2_scheme),
    db: Session = Depends(get_db),
) -> User:
    invalid_token = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Недействительный или просроченный токен. Выйдите и войдите снова.",
        headers={"WWW-Authenticate": "Bearer"},
    )
    user_missing = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Пользователь не найден в базе (возможно, сбросили БД на сервере). Зарегистрируйтесь или войдите снова.",
        headers={"WWW-Authenticate": "Bearer"},
    )

    try:
        payload = decode_token(token, ACCESS_TOKEN_TYPE)
        subject = payload.get("sub")
        if subject is None:
            raise invalid_token
        user_id = int(subject)
    except (TokenError, ValueError):
        raise invalid_token

    user = db.query(User).filter(User.id == user_id).first()
    if user is None:
        raise user_missing
    if user.is_active is False:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Аккаунт отключён")

    expected = request.headers.getlist("X-Expected-User-Id")
    if expected:
        if len(expected) != 1 or not re.fullmatch(r"[1-9][0-9]{0,18}", expected[0]):
            raise HTTPException(status_code=422, detail="Некорректный X-Expected-User-Id")
        verify_expected_owner(user.id, int(expected[0]))
    return user


def verify_expected_owner(user_id: int, expected: int) -> None:
    if expected != user_id:
        raise HTTPException(status_code=409, detail="Аккаунт изменился")
