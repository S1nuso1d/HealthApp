"""Отправка писем: код регистрации, сброс пароля.

Два канала (чтобы работало и с VPN, и без):
1) Brevo HTTPS API (порт 443) — не зависит от блокировок SMTP 465/587
2) SMTP (Mail.ru и др.) — запасной путь, если HTTPS недоступен

Если настроены оба — пробуем по очереди, успех при первом рабочем.
Без настроек — только лог в консоль ([HealthApp mail dev]).
"""

from __future__ import annotations

import logging
import smtplib
import socket
import ssl
from email.message import EmailMessage

import httpx

from app.core.config import settings

logger = logging.getLogger(__name__)

# Для тестов и dev без почты
LAST_SENT_CODES: dict[str, str] = {}
LAST_RESET_CODES: dict[str, str] = {}

_BREVO_URL = "https://api.brevo.com/v3/smtp/email"


def email_delivery_configured() -> bool:
    """Есть ли хотя бы один канал реальной отправки."""
    return bool(settings.BREVO_API_KEY.strip() or settings.SMTP_HOST.strip())


def _log_registration_code(to_email: str, code: str) -> None:
    if email_delivery_configured():
        return  # при реальной отправке коды не должны попадать в логи
    print(
        f"[HealthApp mail dev] Код подтверждения для {to_email}: {code} "
        f"(действует {settings.REGISTRATION_CODE_TTL_MINUTES} мин.)"
    )


def _log_password_reset_code(to_email: str, code: str) -> None:
    if email_delivery_configured():
        return
    print(f"[HealthApp mail dev] Код сброса пароля для {to_email}: {code}")


def _sender_email() -> str:
    return (settings.BREVO_SENDER_EMAIL or settings.SMTP_FROM or settings.SMTP_USER or "").strip()


def _send_via_brevo(*, to_email: str, subject: str, body: str) -> None:
    api_key = settings.BREVO_API_KEY.strip()
    sender = _sender_email()
    if not api_key:
        raise RuntimeError("BREVO_API_KEY пустой")
    if not sender:
        raise RuntimeError("Нет адреса отправителя: задай BREVO_SENDER_EMAIL или SMTP_FROM")

    payload = {
        "sender": {
            "email": sender,
            "name": settings.BREVO_SENDER_NAME.strip() or "HealthApp",
        },
        "to": [{"email": to_email}],
        "subject": subject,
        "textContent": body,
    }
    with httpx.Client(timeout=12.0) as client:
        response = client.post(
            _BREVO_URL,
            headers={
                "accept": "application/json",
                "content-type": "application/json",
                "api-key": api_key,
            },
            json=payload,
        )
    if response.status_code >= 400:
        detail = response.text[:500]
        raise RuntimeError(f"Brevo HTTP {response.status_code}: {detail}")
    logger.info("mail: отправлено через Brevo HTTPS → %s", to_email)


def _smtp_send_with(msg: EmailMessage, *, host: str, port: int, use_ssl: bool, use_tls: bool) -> None:
    """SMTP с предпочтением IPv4 (у VPN часто ломается AAAA к smtp.*)."""
    ctx = ssl.create_default_context()
    timeout = 8.0
    # Временно отдаём только A-записи — и с VPN, и без чаще стабильнее.
    _orig_getaddrinfo = socket.getaddrinfo

    def _ipv4_getaddrinfo(host, port, family=0, type=0, proto=0, flags=0):  # noqa: A002
        return _orig_getaddrinfo(host, port, socket.AF_INET, type, proto, flags)

    socket.getaddrinfo = _ipv4_getaddrinfo  # type: ignore[assignment]
    try:
        if use_ssl or port == 465:
            with smtplib.SMTP_SSL(host, port, timeout=timeout, context=ctx) as smtp:
                if settings.SMTP_USER:
                    smtp.login(settings.SMTP_USER, settings.SMTP_PASSWORD)
                smtp.send_message(msg)
            return

        with smtplib.SMTP(host, port, timeout=timeout) as smtp:
            smtp.ehlo()
            if use_tls:
                smtp.starttls(context=ctx)
                smtp.ehlo()
            if settings.SMTP_USER:
                smtp.login(settings.SMTP_USER, settings.SMTP_PASSWORD)
            smtp.send_message(msg)
    finally:
        socket.getaddrinfo = _orig_getaddrinfo  # type: ignore[assignment]


def _send_via_smtp(msg: EmailMessage) -> None:
    """SMTP; пробуем основной порт и fallback 465/587."""
    host = settings.SMTP_HOST.strip()
    port = settings.SMTP_PORT
    use_ssl = settings.SMTP_USE_SSL or port == 465
    use_tls = settings.SMTP_USE_TLS and not use_ssl

    attempts: list[tuple[int, bool, bool]] = [(port, use_ssl, use_tls)]
    if host.lower() in {"smtp.mail.ru", "smtp.yandex.ru", "smtp.yandex.com", "smtp.gmail.com"}:
        for alt in ((465, True, False), (587, False, True)):
            if alt not in attempts and alt[0] != port:
                attempts.append(alt)

    last_error: BaseException | None = None
    for attempt_port, attempt_ssl, attempt_tls in attempts:
        try:
            _smtp_send_with(
                msg,
                host=host,
                port=attempt_port,
                use_ssl=attempt_ssl,
                use_tls=attempt_tls,
            )
            if (attempt_port, attempt_ssl) != (port, use_ssl):
                logger.warning(
                    "SMTP: отправка удалась через fallback host=%s port=%s ssl=%s",
                    host,
                    attempt_port,
                    attempt_ssl,
                )
            else:
                logger.info("mail: отправлено через SMTP %s:%s", host, attempt_port)
            return
        except BaseException as exc:
            last_error = exc
            logger.warning(
                "SMTP: не удалось host=%s port=%s ssl=%s: %s",
                host,
                attempt_port,
                attempt_ssl,
                exc,
            )
            # Неверный пароль / нужен пароль приложения — второй порт не поможет.
            if isinstance(exc, smtplib.SMTPAuthenticationError):
                break
            # Сеть режет SMTP SSL — второй порт обычно тоже мёртв.
            if "UNEXPECTED_EOF" in str(exc) or "unexpectedly closed" in str(exc).lower():
                logger.warning(
                    "SMTP: похоже провайдер/DPI рвёт SSL к smtp.*. "
                    "Задай BREVO_API_KEY в .env (HTTPS) — письма пойдут без SMTP."
                )
                break
    assert last_error is not None
    if isinstance(last_error, smtplib.SMTPAuthenticationError):
        raise RuntimeError(
            "Mail.ru отклонил SMTP-пароль (535): нужен «пароль приложения», "
            "не пароль входа в почту. Создай: "
            "https://help.mail.ru/mail/security/protection/external "
            "и пропиши в backend/.env → SMTP_PASSWORD=... затем перезапусти uvicorn."
        ) from last_error
    raise RuntimeError(
        "SMTP недоступен с этой сети (обрыв SSL/соединения). "
        "Добавь BREVO_API_KEY в backend/.env — отправка по HTTPS. "
        "См. комментарии в .env / .env.example."
    ) from last_error


def _deliver(*, to_email: str, subject: str, body: str) -> None:
    """Brevo (HTTPS) → SMTP. Успех при первом рабочем канале."""
    errors: list[BaseException] = []

    if settings.BREVO_API_KEY.strip():
        try:
            _send_via_brevo(to_email=to_email, subject=subject, body=body)
            return
        except BaseException as exc:
            errors.append(exc)
            logger.warning("mail: Brevo не удалось (%s) — пробуем SMTP, если настроен", exc)

    if settings.SMTP_HOST.strip():
        msg = EmailMessage()
        msg["Subject"] = subject
        msg["From"] = settings.SMTP_FROM or settings.SMTP_USER
        msg["To"] = to_email
        msg.set_content(body)
        try:
            _send_via_smtp(msg)
            return
        except BaseException as exc:
            errors.append(exc)

    if not email_delivery_configured():
        return

    if len(errors) == 1:
        raise errors[0]
    raise RuntimeError(
        "Не удалось отправить письмо ни через Brevo HTTPS, ни через SMTP: "
        + " | ".join(f"{type(e).__name__}: {e}" for e in errors)
    )


def send_registration_verification_email(to_email: str, code: str) -> None:
    if not settings.is_production:
        LAST_SENT_CODES[to_email.lower()] = code
    _log_registration_code(to_email, code)
    if not email_delivery_configured():
        return

    body = (
        f"Привет!\n\n"
        f"Твой код подтверждения: {code}\n\n"
        f"Он действует {settings.REGISTRATION_CODE_TTL_MINUTES} минут.\n"
        f"Если ты не регистрировался в HealthApp, просто игнорируй это письмо.\n"
    )
    try:
        _deliver(
            to_email=to_email,
            subject="Код подтверждения HealthApp",
            body=body,
        )
    except Exception:
        logger.exception("mail: ошибка отправки кода регистрации")
        raise


def send_password_reset_code_email(to_email: str, code: str) -> None:
    """Код подтверждения сброса пароля. Сам пароль в письме не передаётся."""
    if not settings.is_production:
        LAST_RESET_CODES[to_email.lower()] = code
    _log_password_reset_code(to_email, code)
    if not email_delivery_configured():
        return

    body = (
        f"Привет!\n\n"
        f"Код для сброса пароля HealthApp: {code}\n\n"
        f"Он действует {settings.REGISTRATION_CODE_TTL_MINUTES} минут. Введи его в приложении "
        f"и задай новый пароль.\n"
        f"Если ты не запрашивал сброс — просто игнорируй письмо: пароль не изменится, "
        f"пока код не введён.\n"
    )
    try:
        _deliver(to_email=to_email, subject="Сброс пароля HealthApp", body=body)
    except Exception:
        logger.exception("mail: ошибка отправки кода сброса пароля")
        raise
