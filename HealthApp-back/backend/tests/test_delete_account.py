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
        data={"barcode": barcode, "name": "Продукт автора", "calories_100g": "120.0"},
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
def test_deleting_moderator_preserves_other_members_restrictions(client, db_session):
    import uuid

    from app.core.security import create_access_token
    from app.models.social import ClubRestriction
    from app.models.user import User
    from app.services.account_deletion import delete_user_and_related_data

    def direct_user(prefix: str):
        user = User(
            email=f"{prefix}_{uuid.uuid4().hex[:8]}@example.com",
            hashed_password="not-a-real-hash",
        )
        db_session.add(user)
        db_session.commit()
        return ({"Authorization": f"Bearer {create_access_token(data={'sub': str(user.id)})}"}, user)

    owner_headers, _ = direct_user("club-owner")
    moderator_headers, moderator = direct_user("club-moderator")
    target_headers, target = direct_user("club-target")
    club_response = client.post("/social/clubs", headers=owner_headers, json={"name": "Deletion safety"})
    assert club_response.status_code == 200, club_response.text
    club = club_response.json()
    assert client.post(f"/social/clubs/{club['id']}/join", headers=moderator_headers).status_code == 200
    assert client.post(f"/social/clubs/{club['id']}/join", headers=target_headers).status_code == 200
    assert client.patch(
        f"/social/clubs/{club['id']}/members/{moderator.id}",
        headers=owner_headers,
        json={"role": "moderator"},
    ).status_code == 200
    restriction = client.post(
        f"/social/clubs/{club['id']}/members/{target.id}/restrictions",
        headers=moderator_headers,
        json={"restriction_type": "mute", "reason": "Keep this record"},
    )
    assert restriction.status_code == 201, restriction.text

    delete_user_and_related_data(db_session, moderator.id)

    saved = db_session.query(ClubRestriction).filter(ClubRestriction.id == restriction.json()["id"]).one()
    assert saved.user_id == target.id
    assert saved.actor_id is None
    assert saved.is_active is True
