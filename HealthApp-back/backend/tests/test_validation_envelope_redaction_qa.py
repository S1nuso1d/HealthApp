from app.core.observability import REQUEST_ID_HEADER


def test_custom_validation_returns_422_without_echoing_password(client):
    password = "QA_SYNTHETIC_SENTINEL" + "Ж" * 40
    response = client.post(
        "/auth/register/start",
        json={"email": "qa-redacted@example.com", "password": password},
    )
    assert response.status_code == 422
    body = response.json()
    assert body["request_id"] == response.headers[REQUEST_ID_HEADER]
    assert body["detail"][0]["loc"][-1] == "password"
    assert body["detail"][0]["type"] == "value_error"
    assert "QA_SYNTHETIC_SENTINEL" not in response.text
    assert "input" not in body["detail"][0]
    assert "ctx" not in body["detail"][0]
