def test_hydration_history_pages_and_reports_has_more(client, auth_headers):
    for i in range(5):
        r = client.post(
            "/hydration/",
            json={"amount_ml": 100 + i, "record_time": f"2026-05-14T1{i}:00:00"},
            headers=auth_headers,
        )
        assert r.status_code == 200, r.text

    first = client.get("/hydration/history?limit=2", headers=auth_headers)
    assert first.status_code == 200
    assert len(first.json()) == 2
    assert first.headers["X-Has-More"] == "true"

    last = client.get("/hydration/history?limit=2&offset=4", headers=auth_headers)
    assert len(last.json()) == 1
    assert last.headers["X-Has-More"] == "false"


def test_hydration_history_default_returns_everything_small(client, auth_headers):
    client.post("/hydration/", json={"amount_ml": 250}, headers=auth_headers)
    resp = client.get("/hydration/history", headers=auth_headers)
    assert resp.status_code == 200 and len(resp.json()) == 1
    assert resp.headers["X-Has-More"] == "false"


def test_limit_above_maximum_is_rejected(client, auth_headers):
    assert client.get("/hydration/history?limit=999999", headers=auth_headers).status_code == 422


def test_large_json_responses_are_gzip_compressed(client, auth_headers):
    for i in range(40):
        client.post("/hydration/", json={"amount_ml": 100 + i, "record_time": f"2026-05-14T10:{i:02d}:00"}, headers=auth_headers)
    resp = client.get("/hydration/history", headers={**auth_headers, "Accept-Encoding": "gzip"})
    assert resp.status_code == 200
    assert resp.headers.get("content-encoding") == "gzip"
