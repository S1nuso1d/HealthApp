import logging

from app.core.redact import RedactingFilter, redact


def test_redacts_email_token_and_codes():
    text = "login ivan@example.com Bearer abc.def-123 password=Hunter2 код: 123456 user_id=5"
    out = redact(text)
    assert "ivan@example.com" not in out and "Hunter2" not in out and "123456" not in out
    assert "abc.def-123" not in out
    assert "user_id=5" in out  # технические идентификаторы остаются


def test_redacts_jwt():
    jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcdefghijklmnop"
    assert jwt not in redact(f"token was {jwt} ok")


def test_filter_cleans_log_record():
    record = logging.LogRecord("t", logging.INFO, __file__, 1, "mail to %s", ("a@b.com",), None)
    assert RedactingFilter().filter(record) is True
    assert "a@b.com" not in record.getMessage()
