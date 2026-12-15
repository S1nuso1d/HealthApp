import hashlib
import logging
import secrets
import smtplib
from datetime import datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, Query, status
from fastapi.security import OAuth2PasswordRequestForm
from sqlalchemy import func
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.core.config import settings
from app.core.rate_limit import auth_rate_limit, enforce_key_limit
from app.core.security import (
    REFRESH_TOKEN_TYPE,
    TokenError,
    create_access_token,
    create_refresh_token,
    decode_token,
    get_password_hash,
    token_expiry,
    verify_password,
)
from app.db.database import get_db
from app.models.password_reset import PasswordResetCode
from app.models.pending_registration import PendingRegistration
from app.models.profile import UserProfile
from app.models.user import User
from app.schemas.user import (
    ChangePasswordBody,
    ForgotPasswordBody,
    NicknameCheckResponse,
    PasswordConfirmBody,
    RegisterProfileDraft,
    RegisterStartResponse,
    RegisterVerify,
    ResetPasswordBody,
    Token,
    UserCreate,
    RefreshTokenRequest,
)
from app.services import refresh_token_service
from app.services.nutrition_targets_service import try_calculate_from_profile
from app.services.account_deletion import delete_user_and_related_data
from app.services.registration_email import (
    email_delivery_configured,
    send_password_reset_code_email,
    send_registration_verification_email,
)
from app.services.profile_display import age_from_birth_date, normalize_birth_date, validate_nickname

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/auth", tags=["Auth"])


@router.get(
    "/check-nickname",
    response_model=NicknameCheckResponse,
    summary="Проверить, свободен ли никнейм",
    dependencies=[Depends(auth_rate_limit)],  # без лимита можно перебирать чужие никнеймы
)
def check_nickname(
    nickname: str = Query(..., min_length=1, max_length=32),
    db: Session = Depends(get_db),
):
    try:
        validated = validate_nickname(nickname.strip())
    except ValueError as exc:
        return NicknameCheckResponse(available=False, message=str(exc))
    if not validated:
        return NicknameCheckResponse(available=False, message="Укажите никнейм")
    taken = (
        db.query(UserProfile)
        .filter(func.lower(UserProfile.nickname) == validated.lower())
        .first()
    )
    if taken:
        return NicknameCheckResponse(available=False, message="Этот никнейм уже занят")
    return NicknameCheckResponse(available=True, message=None)


def _smtp_failure_user_message(exc: BaseException) -> str:
    """Человекочитаемое сообщение для ответа API при ошибке отправки почты."""
    if isinstance(exc, smtplib.SMTPAuthenticationError) and exc.args:
        code = exc.args[0]
        resp = exc.args[1] if len(exc.args) > 1 else b""
        if code == 535 and isinstance(resp, (bytes, bytearray)):
            low = resp.lower()
            if b"parol prilozheniya" in low or b"application password" in low:
                return (
                    "Mail.ru: для отправки через SMTP нужен «пароль приложения» "
                    "(не тот пароль, что для входа в почту в браузере). "
                    "Создай его: https://help.mail.ru/mail/security/protection/external "
                    "и укажи в backend/.env в SMTP_PASSWORD. Если в пароле есть символы вроде +, "
                    "заключи значение в кавычки: SMTP_PASSWORD=\"...\"."
                )
    if settings.is_production:
        # Текст ошибки SMTP может раскрыть хост, логин и детали инфраструктуры
        return "Не удалось отправить письмо. Попробуйте позже."
    return f"Не удалось отправить письмо: {exc!s}"


def _ensure_mail_config_or_400() -> None:
    """Если канал задан частично — 400 с понятной подсказкой."""
    if settings.BREVO_API_KEY.strip():
        sender = (settings.BREVO_SENDER_EMAIL or settings.SMTP_FROM or settings.SMTP_USER or "").strip()
        if not sender:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=(
                    "Задан BREVO_API_KEY, но нет адреса отправителя. "
                    "Укажи BREVO_SENDER_EMAIL (тот же email, что подтверждён в Brevo)."
                ),
            )
        return
    if settings.SMTP_HOST.strip():
        if not settings.SMTP_USER.strip() or not settings.SMTP_PASSWORD.strip():
            logger.warning(
                "mail: SMTP_HOST=%r задан, но пустой SMTP_USER или SMTP_PASSWORD",
                settings.SMTP_HOST,
            )
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=(
                    "В backend/.env задан SMTP_HOST, но пусты SMTP_USER или SMTP_PASSWORD. "
                    "Либо заполни их, либо добавь BREVO_API_KEY (HTTPS, работает без VPN)."
                ),
            )


def _validate_profile_identity(
    draft: RegisterProfileDraft, db: Session
) -> tuple[str, str, str | None]:
    """Проверяет имя/фамилию/никнейм анкеты до создания аккаунта."""
    first_name = (draft.first_name or "").strip()
    last_name = (draft.last_name or "").strip()
    if not first_name or not last_name:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Укажите имя и фамилию",
        )
    nickname: str | None = None
    nickname_raw = (draft.nickname or "").strip() or None
    if nickname_raw:
        try:
            nickname = validate_nickname(nickname_raw)
        except ValueError as exc:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=str(exc),
            ) from exc
        if nickname:
            taken = (
                db.query(UserProfile)
                .filter(func.lower(UserProfile.nickname) == nickname.lower())
                .first()
            )
            if taken:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="Этот никнейм уже занят",
                )
    return first_name, last_name, nickname


def _normalize_code(raw: str) -> str:
    digits = "".join(c for c in (raw or "").strip() if c.isdigit())
    if not digits:
        return ""
    tail = digits[-6:]
    return tail.zfill(6)


@router.post(
    "/register/start",
    dependencies=[Depends(auth_rate_limit)],
    response_model=RegisterStartResponse,
    summary="Начать регистрацию — отправить код на email",
)
def register_start(user_data: UserCreate, db: Session = Depends(get_db)):
    email = str(user_data.email).lower().strip()
    # Не даём засыпать чужой адрес письмами (IP-лимита мало: IP можно менять)
    enforce_key_limit(f"reg_start:{email}", "3/900")

    existing = db.query(User).filter(User.email == email).first()
    if existing:
        logger.info("register_start: 400 — email уже зарегистрирован")
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=(
                "Этот email уже зарегистрирован. Открой экран входа и войди с этим email и паролем. "
                "Если забыл пароль — на экране входа нажми «Забыли пароль?»."
            ),
        )

    _ensure_mail_config_or_400()

    code = f"{secrets.randbelow(1_000_000):06d}"
    now = datetime.now(timezone.utc)
    expires = now + timedelta(minutes=settings.REGISTRATION_CODE_TTL_MINUTES)

    hashed = get_password_hash(user_data.password)

    db.query(PendingRegistration).filter(PendingRegistration.email == email).delete()
    pending = PendingRegistration(
        email=email,
        hashed_password=hashed,
        code=code,
        expires_at=expires,
        created_at=now,
    )
    db.add(pending)
    db.commit()

    mail_ok = True
    try:
        send_registration_verification_email(email, code)
    except Exception as e:
        mail_ok = False
        if settings.is_production:
            db.query(PendingRegistration).filter(PendingRegistration.email == email).delete()
            db.commit()
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail=_smtp_failure_user_message(e),
            ) from e
        # Dev: код в консоли ([HealthApp mail dev]) — регистрацию не рвём, пользователю не светим детали.
        logger.warning(
            "register_start: почта недоступна (%s) — в APP_ENV=%s код смотри в консоли backend.",
            e,
            settings.APP_ENV,
        )

    if not email_delivery_configured() or not mail_ok:
        logger.info(
            "register_start: письмо пользователю не обещаем (configured=%s ok=%s)",
            email_delivery_configured(),
            mail_ok,
        )

    # Одинаковый ответ: без технических деталей про SMTP/Brevo/консоль.
    return RegisterStartResponse(
        message=(
            "Код отправлен на почту. Если письма нет — проверь папку «Спам» "
            "и правильность адреса."
        ),
    )


@router.post(
    "/register/complete",
    dependencies=[Depends(auth_rate_limit)],
    response_model=Token,
    summary="Завершить регистрацию — проверить код и создать аккаунт",
)
def register_complete(body: RegisterVerify, db: Session = Depends(get_db)):
    email = str(body.email).lower().strip()
    # Код — 6 цифр (1 млн вариантов): без лимита по email его можно подобрать,
    # меняя IP. 5 попыток на 15 минут на один адрес.
    enforce_key_limit(f"reg_code:{email}", "5/900")
    code = _normalize_code(body.code)
    if len(code) != 6:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Введи 6-значный код из письма",
        )

    existing = db.query(User).filter(User.email == email).first()
    if existing:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Пользователь с таким email уже существует",
        )

    pending = db.query(PendingRegistration).filter(PendingRegistration.email == email).first()
    if not pending:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Сначала запроси код регистрации",
        )

    now = datetime.now(timezone.utc)
    if pending.expires_at.tzinfo is None:
        expires = pending.expires_at.replace(tzinfo=timezone.utc)
    else:
        expires = pending.expires_at
    if now > expires:
        db.delete(pending)
        db.commit()
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Код истёк — запроси новый",
        )

    if not verify_password(body.password, pending.hashed_password):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Неверный пароль (должен совпадать с указанным при запросе кода)",
        )

    if not secrets.compare_digest(pending.code, code):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Неверный код",
        )

    draft: RegisterProfileDraft | None = body.profile
    first_name = last_name = ""
    nickname: str | None = None
    if draft is not None:
        # Анкету проверяем ДО создания аккаунта: иначе при ошибке (например, ник занят)
        # код уже «сгорел», и регистрацию приходится начинать заново.
        first_name, last_name, nickname = _validate_profile_identity(draft, db)

    new_user = User(email=email, hashed_password=pending.hashed_password)
    db.add(new_user)
    db.flush()  # нужен id; транзакцию фиксируем один раз в конце

    profile = UserProfile(user_id=new_user.id)
    if draft is not None:
        profile.first_name = first_name
        profile.last_name = last_name
        profile.nickname = nickname
        birth_date = normalize_birth_date(draft.birth_date)
        if birth_date:
            profile.birth_date = birth_date
            profile.age = age_from_birth_date(birth_date) or draft.age
        else:
            profile.age = draft.age
        if draft.sex:
            profile.sex = draft.sex.strip()
        if draft.height_cm is not None:
            profile.height_cm = draft.height_cm
        if draft.weight_kg is not None:
            profile.weight_kg = draft.weight_kg
        if draft.goal:
            profile.goal = draft.goal.strip()
        profile.activity_level = (draft.activity_level or "medium").strip() or "medium"
        profile.is_vegetarian = draft.is_vegetarian
        profile.has_allergies = draft.has_allergies
        profile.allergies_text = (draft.allergies_text or "").strip() or None
        targets = try_calculate_from_profile(
            profile.age,
            profile.sex,
            profile.height_cm,
            profile.weight_kg,
            profile.activity_level,
            profile.goal,
        )
        if targets:
            profile.target_daily_calories = targets.target_daily_calories
            profile.target_protein_g = targets.target_protein_g
            profile.target_fat_g = targets.target_fat_g
            profile.target_carbs_g = targets.target_carbs_g
            profile.target_water_ml = targets.target_water_ml
            profile.target_sleep_hours = targets.target_sleep_hours
            profile.target_steps = targets.target_steps
    profile.onboarding_completed = True
    db.add(profile)
    db.delete(pending)
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Не удалось завершить регистрацию: email или никнейм уже заняты",
        ) from None
    db.refresh(new_user)

    access_token = create_access_token(data={"sub": str(new_user.id)})
    refresh_token = create_refresh_token(data={"sub": str(new_user.id)})
    return {
        "access_token": access_token,
        "refresh_token": refresh_token,
        "token_type": "bearer",
    }


@router.post(
    "/login",
    dependencies=[Depends(auth_rate_limit)],
    response_model=Token,
    summary="Вход в систему",
    description="OAuth2-логин. В поле username нужно вводить email, в поле password — пароль.",
    response_description="JWT токен доступа",
)
def login(
    form_data: OAuth2PasswordRequestForm = Depends(),
    db: Session = Depends(get_db),
):
    email = form_data.username.lower().strip()
    user = db.query(User).filter(User.email == email).first()

    if not user or not verify_password(form_data.password, user.hashed_password):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Неверный email или пароль",
        )

    access_token = create_access_token(data={"sub": str(user.id)})
    refresh_token = create_refresh_token(data={"sub": str(user.id)})

    return {
        "access_token": access_token,
        "refresh_token": refresh_token,
        "token_type": "bearer",
    }


@router.post(
    "/refresh",
    dependencies=[Depends(auth_rate_limit)],
    response_model=Token,
    summary="Обновить токен",
    description="Обновление access токена с помощью refresh токена",
    response_description="Новые JWT токены",
)
def refresh_token(
    body: RefreshTokenRequest,
    db: Session = Depends(get_db),
):
    invalid_token = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Недействительный или просроченный refresh токен",
        headers={"WWW-Authenticate": "Bearer"},
    )
    reused_token = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail=(
            "Этот refresh токен уже использован. Из соображений безопасности все "
            "сессии завершены — войдите снова."
        ),
        headers={"WWW-Authenticate": "Bearer"},
    )

    try:
        payload = decode_token(body.refresh_token, REFRESH_TOKEN_TYPE)
        subject = payload.get("sub")
        if subject is None:
            raise invalid_token
        user_id = int(subject)
    except (TokenError, ValueError):
        raise invalid_token

    user = db.query(User).filter(User.id == user_id).first()
    if user is None:
        raise invalid_token

    jti = payload.get("jti", "")
    if refresh_token_service.is_revoked(db, jti):
        # Токен одноразовый: повторное предъявление означает, что копия утекла
        refresh_token_service.revoke_all_for_user(db, user, reason="reuse_detected")
        logger.warning("refresh: повторное использование jti=%s user_id=%s", jti, user.id)
        raise reused_token

    if refresh_token_service.issued_before_cutoff(user, payload.get("iat")):
        raise invalid_token

    if not refresh_token_service.revoke(
        db,
        jti=jti,
        user_id=user.id,
        expires_at=token_expiry(payload),
    ):
        # Параллельный запрос уже потратил этот токен — второй пары не выдаём
        raise invalid_token

    new_access_token = create_access_token(data={"sub": str(user.id)})
    new_refresh_token = create_refresh_token(data={"sub": str(user.id)})

    return {
        "access_token": new_access_token,
        "refresh_token": new_refresh_token,
        "token_type": "bearer",
    }


@router.post(
    "/logout",
    summary="Выйти и отозвать refresh токены",
    description=(
        "Завершает сессии пользователя: все ранее выданные refresh токены перестают "
        "работать. Access токен доживает свой короткий срок."
    ),
)
def logout(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    refresh_token_service.revoke_all_for_user(db, current_user, reason="logout")
    return {"message": "Сессии завершены"}


def _reset_code_hash(email: str, code: str) -> str:
    return hashlib.sha256(f"{settings.SECRET_KEY}:reset:{email}:{code}".encode("utf-8")).hexdigest()


@router.post(
    "/forgot-password",
    dependencies=[Depends(auth_rate_limit)],
    response_model=RegisterStartResponse,
    summary="Сброс пароля — код на email",
    description="Если аккаунт существует, на почту уходит 6-значный код. Пароль не меняется до ввода кода. Ответ одинаковый, чтобы не подбирать email.",
)
def forgot_password(body: ForgotPasswordBody, db: Session = Depends(get_db)):
    email = str(body.email).lower().strip()
    # Пароль здесь НЕ меняется: на почту уходит код, пароль меняется в /reset-password.
    # Раньше любой, кто знал чужой email, мог сбросить пароль владельца.
    enforce_key_limit(f"forgot:{email}", "3/3600")

    _ensure_mail_config_or_400()

    public_msg = (
        "Если этот email зарегистрирован в HealthApp, мы отправили на него код для сброса пароля. "
        f"Код действует {settings.REGISTRATION_CODE_TTL_MINUTES} минут."
    )

    user = db.query(User).filter(User.email == email).first()
    if not user:
        logger.info("forgot_password: email не найден")
        return RegisterStartResponse(message=public_msg)

    code = f"{secrets.randbelow(10**6):06d}"
    now = datetime.now(timezone.utc)
    row = db.query(PasswordResetCode).filter(PasswordResetCode.email == email).first()
    if row is None:
        row = PasswordResetCode(email=email, created_at=now)
        db.add(row)
    row.code_hash = _reset_code_hash(email, code)
    row.attempts = 0
    row.expires_at = now + timedelta(minutes=settings.REGISTRATION_CODE_TTL_MINUTES)
    row.created_at = now
    db.commit()

    try:
        send_password_reset_code_email(email, code)
    except Exception as e:
        db.delete(row)
        db.commit()
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail=_smtp_failure_user_message(e),
        ) from e

    logger.info("forgot_password: код сброса отправлен user_id=%s", user.id)
    return RegisterStartResponse(message=public_msg)


@router.post(
    "/reset-password",
    dependencies=[Depends(auth_rate_limit)],
    response_model=RegisterStartResponse,
    summary="Сброс пароля по коду из письма",
    description="Проверяет код из письма и задаёт новый пароль. Все прежние сессии завершаются.",
)
def reset_password(body: ResetPasswordBody, db: Session = Depends(get_db)):
    email = str(body.email).lower().strip()
    enforce_key_limit(f"reset:{email}", "5/900")  # 6 цифр нельзя оставлять без лимита по адресу

    invalid = HTTPException(
        status_code=status.HTTP_400_BAD_REQUEST,
        detail="Неверный или просроченный код",
    )
    row = db.query(PasswordResetCode).filter(PasswordResetCode.email == email).first()
    if row is None:
        raise invalid

    expires = row.expires_at if row.expires_at.tzinfo else row.expires_at.replace(tzinfo=timezone.utc)
    if datetime.now(timezone.utc) > expires or row.attempts >= 5:
        db.delete(row)
        db.commit()
        raise invalid

    code = _normalize_code(body.code)
    if not secrets.compare_digest(row.code_hash, _reset_code_hash(email, code)):
        row.attempts += 1
        db.commit()
        raise invalid

    user = db.query(User).filter(User.email == email).first()
    if user is None:
        db.delete(row)
        db.commit()
        raise invalid

    user.hashed_password = get_password_hash(body.new_password)
    db.delete(row)
    db.commit()
    refresh_token_service.revoke_all_for_user(db, user, reason="password_reset")
    logger.info("reset_password: пароль изменён user_id=%s", user.id)
    return RegisterStartResponse(message="Пароль изменён. Войди с новым паролем.")


@router.post(
    "/change-password",
    summary="Сменить пароль (нужен вход)",
    description="Текущий пароль и новый (не короче 6 символов).",
)
def change_password(
    body: ChangePasswordBody,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    if not verify_password(body.current_password, current_user.hashed_password):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Неверный текущий пароль",
        )
    if body.current_password == body.new_password:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Новый пароль должен отличаться от текущего",
        )
    current_user.hashed_password = get_password_hash(body.new_password)
    db.commit()
    # Смена пароля должна выбивать чужие сессии, иначе украденный refresh живёт 30 дней
    refresh_token_service.revoke_all_for_user(db, current_user, reason="password_changed")
    return {"message": "Пароль успешно изменён"}


@router.post(
    "/delete-account",
    summary="Удалить аккаунт навсегда",
    description="Требует текущий пароль. Удаляет пользователя и все связанные данные.",
)
def delete_account(
    body: PasswordConfirmBody,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    if not verify_password(body.password, current_user.hashed_password):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Неверный пароль",
        )
    uid = current_user.id
    delete_user_and_related_data(db, uid)
    return {"message": "Аккаунт удалён"}
