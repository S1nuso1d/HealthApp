from __future__ import annotations

import re

from app.main import app


def test_all_openapi_secured_operations_reject_anonymous_requests(client):
    """Probe every operation declaring auth with concrete path parameters.

    The test uses the disposable fixture, no real account, no external services.
    Missing/invalid bodies remain negative test cases, not positive coverage.
    """
    schema = app.openapi()
    methods = {"get", "post", "put", "patch", "delete"}
    failures = []
    checked = 0
    for template, operations in schema["paths"].items():
        for method, operation in operations.items():
            if method not in methods or not operation.get("security"):
                continue
            path = re.sub(r"\{[^}]+\}", "1", template)
            kwargs = {"json": {}} if method in {"post", "put", "patch"} else {}
            response = client.request(method.upper(), path, **kwargs)
            checked += 1
            if response.status_code not in (401, 403):
                failures.append((method.upper(), template, response.status_code))
    assert checked > 150, f"Unexpectedly small protected contract: {checked}"
    assert not failures, f"Anonymous authentication guard unexpected statuses: {failures}"
