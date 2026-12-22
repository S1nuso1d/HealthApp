from io import BytesIO

from PIL import Image

from app.models.user import User
from test_meal_planning import ENTRIES, START, WEEK, headers
from test_personal_recipes import PATH, RECIPE


def jpeg_input():
    output = BytesIO()
    exif = Image.Exif()
    exif[0x010F] = "private fixture"
    Image.new("RGB", (1600, 900), "orange").save(output, "JPEG", exif=exif)
    return output.getvalue()


def test_private_photo_upload_and_existing_plan_projection(client, db_session, test_user):
    h = headers(test_user)
    outsider = User(email="photo-other@example.test", hashed_password="fixture-only")
    db_session.add(outsider)
    db_session.commit()
    another = headers(outsider)
    recipe = client.post(PATH, json=RECIPE, headers=h).json()
    path = f"{PATH}/{recipe['recipe_id']}/photo"
    assert client.get(path, headers=h).status_code == 404
    selection = dict(week_start=START, date=START, slot="lunch", source="personal",
                     recipe_id=recipe["recipe_id"], servings=3, version=recipe["version"])
    assert client.put(ENTRIES, headers=h, json=selection).status_code == 200
    files = {"file": ("source.jpg", jpeg_input(), "image/jpeg")}
    assert client.post(path, headers=another, files=files).status_code == 404
    uploaded = client.post(path, headers=h, files=files)
    assert uploaded.status_code == 200
    revision = uploaded.json()["photo_revision"]
    assert revision and uploaded.json()["version"] == recipe["version"]
    assert client.get(path).status_code == 401
    assert client.get(path, headers=another).status_code == 404
    response = client.get(path, headers=h)
    assert response.status_code == 200
    assert response.headers["Content-Type"] == "image/jpeg"
    assert "no-store" in response.headers["Cache-Control"]
    with Image.open(BytesIO(response.content)) as img:
        assert max(img.size) == 1280 and not img.getexif()
    assert any(item["photo_revision"] == revision for item in client.get(PATH, headers=h).json()["items"])
    current = client.get(WEEK, headers=h, params={"week_start": START}).json()["entries"][0]["recipe"]
    assert current["photo_revision"] == revision and current["ingredients"][0]["amount"] == 150
    assert client.post(path, headers=h, files={"file": ("bad.jpg", b"no image", "image/jpeg")}).status_code == 422
    assert client.get(path, headers=h).content == response.content
    assert client.post(path, headers=h, files=files).json()["photo_revision"] != revision


def test_photo_payload_limits_and_erasure(client, db_session, test_user):
    from app.core.security import get_password_hash
    from app.models.personal_recipe_photo import PersonalRecipePhoto

    test_user.hashed_password = get_password_hash("test-only-confirmation")
    db_session.commit()
    uid = test_user.id
    auth = headers(test_user)
    recipe = client.post(PATH, headers=auth, json=RECIPE).json()
    key = recipe["recipe_id"]
    path = f"{PATH}/{key}/photo"
    assert client.post(path, headers=auth, files={"file": ("large.jpg", b"x" * (5 * 1024**2 + 1), "image/jpeg")}).status_code == 413
    assert client.post(path, headers=auth, files={"file": ("f.jpg", jpeg_input(), "image/jpeg")}).status_code == 200
    assert db_session.get(PersonalRecipePhoto, (uid, key)) is not None
    assert client.post("/auth/delete-account", headers=auth, json={"password": "test-only-confirmation"}).status_code == 200
    assert db_session.get(PersonalRecipePhoto, (uid, key)) is None


def test_photo_high_entropy_is_bounded_for_android_loader():
    from random import Random

    from app.services.recipe_photo import normalized_recipe_photo

    edge = 1280
    source = Image.frombytes("RGB", (edge, edge), Random(42).randbytes(edge * edge * 3))
    payload = BytesIO()
    source.save(payload, "PNG")
    assert len(payload.getvalue()) <= 5 * 1024**2
    normalized = normalized_recipe_photo(payload.getvalue())
    assert len(normalized) <= 512 * 1024
    with Image.open(BytesIO(normalized)) as photo:
        photo.load()
        assert max(photo.size) <= edge and not photo.getexif()
