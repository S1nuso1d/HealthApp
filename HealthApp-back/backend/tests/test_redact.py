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



def test_redacts_sensitive_url_query():
    raw = "GET https://example.test/search?search_terms=private-diet&session=private-value"
    result = redact(raw)
    assert "private-diet" not in result and "private-value" not in result
    assert "https://example.test/search" in result


def test_exception_formatters_do_not_include_record_values():
    import sys

    from app.core.observability import JsonLogFormatter, SafeTextLogFormatter

    try:
        raise ValueError("private-health-measurement=987654321")
    except ValueError:
        info = sys.exc_info()
    record = logging.LogRecord("t", logging.ERROR, __file__, 1, "failed", (), info)
    for formatter in (JsonLogFormatter(), SafeTextLogFormatter("%(message)s")):
        result = formatter.format(record)
        assert "private-health-measurement" not in result
        assert "987654321" not in result
        assert "ValueError" in result
