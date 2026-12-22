"""Run disposable API pytest and produce a request/route coverage matrix.

Only ASGI TestClient responses are recorded. No request bodies, query strings,
authorization, response bodies, or actual external HTTP requests are retained.
The matrix counts HTTP status evidence, not assertion or branch coverage.
"""
from __future__ import annotations

import argparse
from collections import Counter, defaultdict
from pathlib import Path
import os
import sys
from threading import Lock


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    output = args.out.resolve()
    root = Path(__file__).resolve().parents[1]
    os.chdir(root)
    sys.path.insert(0, str(root))
    os.environ.update({
        "PYTHON_DOTENV_DISABLED": "1",
        "PYTHONDONTWRITEBYTECODE": "1",
        "APP_ENV": "dev",
        "DATABASE_URL": "sqlite:///:memory:",
        "LLM_ENABLED": "false",
        "AI_FALLBACK_ENABLED": "false",
        "BREVO_API_KEY": "",
        "SMTP_HOST": "",
        "SMTP_USER": "",
        "SMTP_PASSWORD": "",
        "FATSECRET_CONSUMER_KEY": "",
        "FATSECRET_CONSUMER_SECRET": "",
    })

    import httpx
    import pytest
    from fastapi.routing import APIRoute
    from starlette.testclient import TestClient

    visits: Counter[tuple[str, str, int]] = Counter()
    lock = Lock()
    orig_send = httpx.Client.send
    orig_async_send = httpx.AsyncClient.send

    def record(request: httpx.Request, response: httpx.Response) -> None:
        with lock:
            visits[(request.method, request.url.path, response.status_code)] += 1

    def send(self, request, *args, **kwargs):
        response = orig_send(self, request, *args, **kwargs)
        if isinstance(self, TestClient):
            record(request, response)
        return response

    async def async_send(self, request, *args, **kwargs):
        response = await orig_async_send(self, request, *args, **kwargs)
        if isinstance(getattr(self, "_transport", None), httpx.ASGITransport):
            record(request, response)
        return response

    httpx.Client.send = send
    httpx.AsyncClient.send = async_send
    try:
        exit_code = int(pytest.main(["-p", "no:cacheprovider", "-o", "addopts=", "-q"]))
    finally:
        httpx.Client.send = orig_send
        httpx.AsyncClient.send = orig_async_send

    from app.main import app

    routes = [route for route in app.routes if isinstance(route, APIRoute) and route.include_in_schema]
    contract = {(method, route.path) for route in routes for method in (route.methods or ())}
    evidence: dict[tuple[str, str], Counter[int]] = defaultdict(Counter)
    unmatched = 0
    for (method, path, status), count in visits.items():
        matched = next((route for route in routes
                        if method in (route.methods or ()) and route.path_regex.fullmatch(path)), None)
        if matched is None:
            unmatched += count
        else:
            evidence[(method, matched.path)][status] += count

    hit = sum(bool(evidence[key]) for key in contract)
    success = sum(any(200 <= status < 300 for status in evidence[key]) for key in contract)
    rejection = sum(any(400 <= status < 500 for status in evidence[key]) for key in contract)
    both = sum(any(200 <= status < 300 for status in evidence[key]) and
               any(400 <= status < 500 for status in evidence[key]) for key in contract)
    lines = [
        "# HTTP QA matrix — disposable SQLite",
        "",
        f"Pytest exit code: {exit_code}. Contract operations: {len(contract)}; hit: {hit}; ",
        f"2xx evidence: {success}; 4xx evidence: {rejection}; both: {both}; unhit: {len(contract)-hit}. ",
        f"ASGI responses recorded: {sum(visits.values())}; unmatched (e.g. intentional unknown routes): {unmatched}.",
        "",
        "This is route-hit evidence, NOT proof of every input, assertion, branch or device flow.",
        "A 5xx can be an asserted degraded provider response; consult module QA reports and pytest output.",
        "No concrete object identifiers, request queries/bodies, or tokens are written.",
        "",
        "| Method | OpenAPI path | Observed HTTP codes (counts) |",
        "|---|---|---|",
    ]
    for method, path in sorted(contract, key=lambda item: (item[1], item[0])):
        counts = evidence[(method, path)]
        values = ", ".join(f"{status} × {count}" for status, count in sorted(counts.items()))
        lines.append(f"| {method} | {path} | {values or 'NOT_HIT'} |")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"HTTP matrix: hit {hit}/{len(contract)}, success and rejection {both}, unhit {len(contract)-hit}")
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
