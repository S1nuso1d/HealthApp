"""Сброс пароля: код из письма, пароль не меняется до подтверждения."""

import uuid

from app.core.security import get_password_hash
from app.models.user import User
from app.services.registration_email import LAST_RESET_CODES


def _make_user(db_session, password="old-password-1"):
    email = f"reset_{uuid.uuid4().hex[:10]}@example.com"
    db_session.add(User(email=email, hashed_password=get_password_hash(password)))
    db_session.commit()
    return email


def _login(client, email, password):
    return client.post("/auth/login", data={"username": email, "password": password})


def test_forgot_password_does_not_change_password(client, db_session):
    email = _make_user(db_session)
    resp = client.post("/auth/forgot-password", json={"email": email})
    assert resp.status_code == 200, resp.text
    assert email in LAST_RESET_CODES
    # Раньше пароль тут же заменялся временным — любой мог «выбить» чужой аккаунт
    assert _login(client, email, "old-password-1").status_code == 200


def test_forgot_password_same_answer_for_unknown_email(client):
    resp = client.post("/auth/forgot-password", json={"email": "nobody@example.com"})
    assert resp.status_code == 200


def test_reset_with_wrong_code_fails_and_right_code_works_once(client, db_session):
    email = _make_user(db_session)
    client.post("/auth/forgot-password", json={"email": email})
    code = LAST_RESET_CODES[email]
    wrong = "000000" if code != "000000" else "111111"

    bad = client.post("/auth/reset-password", json={"email": email, "code": wrong, "new_password": "new-password-2"})
    assert bad.status_code == 400

    ok = client.post("/auth/reset-password", json={"email": email, "code": code, "new_password": "new-password-2"})
    assert ok.status_code == 200, ok.text
    assert _login(client, email, "new-password-2").status_code == 200
    assert _login(client, email, "old-password-1").status_code == 401

    reuse = client.post("/auth/reset-password", json={"email": email, "code": code, "new_password": "another-pass-3"})
    assert reuse.status_code == 400


def test_code_is_burned_after_too_many_wrong_attempts(client, db_session):
    email = _make_user(db_session)
    client.post("/auth/forgot-password", json={"email": email})
    code = LAST_RESET_CODES[email]
    wrong = "000000" if code != "000000" else "111111"
    for _ in range(5):
        client.post("/auth/reset-password", json={"email": email, "code": wrong, "new_password": "new-password-2"})
    late = client.post("/auth/reset-password", json={"email": email, "code": code, "new_password": "new-password-2"})
    assert late.status_code == 400
