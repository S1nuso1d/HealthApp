from app.core.observability import _safe_log_path


def test_doctor_report_share_token_is_redacted_from_access_log_path():
    token = "super-secret-share-token"
    path = f"/export/doctor-report/shared/{token}"

    assert _safe_log_path(path) == "/export/doctor-report/shared/[REDACTED]"
    assert token not in _safe_log_path(path)


def test_other_request_paths_are_not_modified_by_share_redaction():
    path = "/export/doctor-report/shares"

    assert _safe_log_path(path) == path
