"""Проверка отправки почты: python scripts/test_mail.py you@mail.ru"""

from __future__ import annotations

import sys
from pathlib import Path

BACKEND_ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(BACKEND_ROOT))

from app.services.registration_email import email_delivery_configured, send_registration_verification_email


def main() -> None:
    to = (sys.argv[1] if len(sys.argv) > 1 else "").strip()
    if not to:
        print("Usage: python scripts/test_mail.py you@mail.ru")
        sys.exit(2)
    if not email_delivery_configured():
        print("Нет BREVO_API_KEY и SMTP_HOST — настрой backend/.env")
        sys.exit(1)
    send_registration_verification_email(to, "123456")
    print("OK: отправка без исключения (смотри почту / консоль)")


if __name__ == "__main__":
    main()
