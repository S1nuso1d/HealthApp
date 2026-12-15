def test_delete_account_wrong_password(client, auth_headers):
    resp = client.post(
        "/auth/delete-account",
        json={"password": "wrong-password-xyz"},
        headers=auth_headers,
    )
    assert resp.status_code == 400


def test_delete_account_then_login_fails(client):
    import uuid

    from app.services.registration_email import LAST_SENT_CODES

    email = f"del_{uuid.uuid4().hex[:8]}@example.com"
    password = "testpassword123"
    reg = client.post(
        "/auth/register/start",
        json={"email": email, "password": password},
    )
    assert reg.status_code == 200, reg.text
    code = LAST_SENT_CODES[email.lower()]
    reg2 = client.post(
        "/auth/register/complete",
        json={"email": email, "password": password, "code": code},
    )
    assert reg2.status_code == 200, reg2.text
    token = reg2.json()["access_token"]
    headers = {"Authorization": f"Bearer {token}"}

    del_resp = client.post(
        "/auth/delete-account",
        json={"password": password},
        headers=headers,
    )
    assert del_resp.status_code == 200, del_resp.text

    login = client.post(
        "/auth/login",
        data={"username": email, "password": password},
    )
    assert login.status_code == 401


def test_deleting_an_author_of_catalog_products_works_and_the_product_stays(client):
    """Раньше PostgreSQL отказывался удалять пользователя, добавившего свой продукт (FK без каскада)."""
    from tests.test_resource_isolation import make_user

    owner = make_user(client)
    other = make_user(client)
    body12 = "460700155104"
    total = sum(int(c) * (3 if i % 2 else 1) for i, c in enumerate(body12))
    barcode = body12 + str((10 - total % 10) % 10)

    created = client.post(
        "/meal/foods/catalog",
        data={"barcode": barcode, "name": "Продукт автора", "calories_100g": 120.0},
        headers=owner,
    )
    assert created.status_code == 200, created.text
    item_id = created.json()["id"]
    client.put("/day-tags/2026-10-10", json={"tag": "ill"}, headers=owner)

    deleted = client.post("/auth/delete-account", json={"password": "testpassword123"}, headers=owner)
    assert deleted.status_code == 200, deleted.text

    still_there = client.get(f"/meal/foods/catalog/{item_id}", headers=other)
    assert still_there.status_code == 200
    assert still_there.json()["name"] == "Продукт автора"
