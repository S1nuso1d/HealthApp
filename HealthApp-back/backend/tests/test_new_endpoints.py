"""Эндпоинты, добавленные вместе с новыми экранами приложения."""

from datetime import date, datetime, timedelta, timezone

from app.models.daily_health_summary import DailyHealthSummary
from app.models.health import CycleEntry
from app.models.profile import UserProfile
from app.models.user import User


def _current_user(db_session) -> User:
    return db_session.query(User).order_by(User.id.desc()).first()


def _profile(db_session, user_id: int, **fields) -> UserProfile:
    """Профиль создаётся при регистрации, поэтому его правим, а не вставляем заново."""
    profile = db_session.query(UserProfile).filter(UserProfile.user_id == user_id).first()
    if profile is None:
        profile = UserProfile(user_id=user_id)
        db_session.add(profile)
    for key, value in fields.items():
        setattr(profile, key, value)
    db_session.commit()
    return profile


# --------------------------------------------------------------------------
# Состояние: поле wellbeing раньше существовало в модели, но не в API
# --------------------------------------------------------------------------


def test_wellbeing_round_trips_through_api(client, auth_headers):
    resp = client.post(
        "/states/",
        headers=auth_headers,
        json={
            "mood": 7,
            "energy": 6,
            "stress": 3,
            "focus": 8,
            "wellbeing": 9,
            "record_time": datetime.now(timezone.utc).isoformat(),
            "notes": None,
        },
    )
    assert resp.status_code == 200, resp.text
    assert resp.json()["wellbeing"] == 9

    listing = client.get("/states/", headers=auth_headers)
    assert listing.status_code == 200
    assert listing.json()[0]["wellbeing"] == 9


# --------------------------------------------------------------------------
# Факторы влияния
# --------------------------------------------------------------------------


def test_influence_factors_reports_insufficient_data(client, auth_headers):
    resp = client.get("/analytics/influence-factors?days=14", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["has_enough_data"] is False
    assert body["factors"] == []
    assert body["message"]


# --------------------------------------------------------------------------
# Сравнение запусков аналитики
# --------------------------------------------------------------------------


def test_compare_requires_two_runs(client, auth_headers):
    resp = client.get("/analytics/compare", headers=auth_headers)
    assert resp.status_code == 409
    assert "два пересчёта" in resp.json()["detail"]


def test_compare_two_runs(client, auth_headers):
    first = client.post("/analytics/rebuild?days=7", headers=auth_headers)
    assert first.status_code == 200, first.text
    second = client.post("/analytics/rebuild?days=7", headers=auth_headers)
    assert second.status_code == 200, second.text

    resp = client.get("/analytics/compare", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["summary"]["current_run_id"] == second.json()["id"]
    assert body["summary"]["previous_run_id"] == first.json()["id"]
    metrics = {d["metric"] for d in body["score_deltas"]}
    assert "nutrition_score" in metrics
    assert body["progress_insights"]


# --------------------------------------------------------------------------
# Сохранённые рекомендации
# --------------------------------------------------------------------------


def test_saved_recommendations_listing_and_status(client, auth_headers, db_session):
    from app.models.saved_recommendation import SavedRecommendation

    user = _current_user(db_session)
    db_session.add(
        SavedRecommendation(
            user_id=user.id,
            category="sleep",
            title="Ложиться раньше",
            description="Сдвиньте отбой на 30 минут",
            priority="high",
            status="new",
        )
    )
    db_session.commit()

    listing = client.get("/analytics/saved-recommendations", headers=auth_headers)
    assert listing.status_code == 200, listing.text
    items = listing.json()
    assert len(items) == 1
    item_id = items[0]["id"]

    patched = client.patch(
        f"/analytics/saved-recommendations/{item_id}?status=read",
        headers=auth_headers,
    )
    assert patched.status_code == 200
    assert patched.json()["status"] == "read"

    filtered = client.get(
        "/analytics/saved-recommendations?status=new", headers=auth_headers
    )
    assert filtered.json() == []


def test_saved_recommendation_rejects_bad_status(client, auth_headers):
    resp = client.patch(
        "/analytics/saved-recommendations/1?status=whatever", headers=auth_headers
    )
    assert resp.status_code == 422


# --------------------------------------------------------------------------
# Экспорт
# --------------------------------------------------------------------------


def test_export_report_contains_period_and_scores(client, auth_headers, db_session):
    user = _current_user(db_session)
    db_session.add(
        DailyHealthSummary(
            user_id=user.id,
            summary_date=date.today(),
            total_sleep_hours=7.5,
            total_water_ml=2100,
            total_calories=1950.0,
            total_caffeine_mg=80.0,
            total_steps=8400,
            total_active_minutes=35,
            workouts_count=1,
            total_state_score=72.0,
        )
    )
    db_session.commit()

    resp = client.get("/export/report?days=30", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["meta"]["period_days"] == 30
    assert "nutrition_score" in body["scores"]
    assert len(body["daily"]) == 1
    assert body["daily"][0]["steps"] == 8400


def test_export_csv_is_semicolon_separated_with_bom(client, auth_headers, db_session):
    user = _current_user(db_session)
    db_session.add(
        DailyHealthSummary(
            user_id=user.id,
            summary_date=date.today(),
            total_sleep_hours=8.0,
            total_water_ml=2500,
            total_calories=2000.0,
            total_caffeine_mg=0.0,
            total_steps=10000,
            total_active_minutes=40,
            workouts_count=1,
            total_state_score=80.0,
        )
    )
    db_session.commit()

    resp = client.get("/export/csv?days=7", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    text = resp.content.decode("utf-8")
    assert text.startswith("\ufeff")
    header = text.splitlines()[0].lstrip("\ufeff")
    assert header.split(";")[0] == "date"
    assert "steps" in header


# --------------------------------------------------------------------------
# Наблюдения по фазам цикла
# --------------------------------------------------------------------------


def test_cycle_insights_requires_female_profile(client, auth_headers, db_session):
    user = _current_user(db_session)
    _profile(db_session, user.id, sex="male")

    resp = client.get("/cycle/insights", headers=auth_headers)
    assert resp.status_code == 403


def test_cycle_insights_returns_phase_stats(client, auth_headers, db_session):
    user = _current_user(db_session)
    _profile(db_session, user.id, sex="female")

    # Два цикла по 28 дней, чтобы средняя длина считалась по фактическим данным.
    first_start = date.today() - timedelta(days=56)
    for offset in (0, 28):
        start = first_start + timedelta(days=offset)
        db_session.add(
            CycleEntry(
                user_id=user.id,
                start_date=start,
                end_date=start + timedelta(days=4),
            )
        )
    db_session.commit()

    resp = client.get("/cycle/insights?months=6", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["average_cycle_length"] == 28
    assert body["average_period_length"] == 5
    assert body["tracked_cycles"] == 1
    phases = [row["phase"] for row in body["phase_stats"]]
    assert phases == ["menstrual", "follicular", "ovulation", "luteal"]
    assert body["current_phase"] in {"menstrual", "follicular", "ovulation", "luteal"}
    assert "recovery_tip" in body
    assert "activity_minutes" in body["phase_stats"][0]



# --------------------------------------------------------------------------
# Конструктор медицинского отчёта
# --------------------------------------------------------------------------


def test_doctor_report_uses_selected_metrics_and_exact_date_range(
    client, auth_headers, db_session
):
    from app.models.health_sample import HealthSample

    user = _current_user(db_session)
    now = datetime.now(timezone.utc)
    db_session.add(
        HealthSample(
            user_id=user.id,
            recorded_at=now,
            metric="heart_rate_bpm",
            value1=72,
            source="health_connect",
        )
    )
    db_session.add(
        HealthSample(
            user_id=user.id,
            recorded_at=now - timedelta(days=3),
            metric="heart_rate_bpm",
            value1=80,
            source="health_connect",
        )
    )
    db_session.commit()

    today = date.today().isoformat()
    response = client.get(
        f"/export/doctor-report?start_date={today}&end_date={today}"
        "&metrics=measurements",
        headers=auth_headers,
    )

    assert response.status_code == 200, response.text
    body = response.json()
    assert body["meta"]["period_days"] == 1
    assert body["selected_metrics"] == ["measurements"]
    assert set(body["data"]) == {"measurements"}
    assert len(body["data"]["measurements"]) == 1
    assert body["data"]["measurements"][0]["value1"] == 72
    assert body["data"]["measurements"][0]["metric"] == "heart_rate_bpm"


def test_doctor_report_rejects_invalid_period_and_unknown_metric(client, auth_headers):
    today = date.today()
    reversed_period = client.get(
        f"/export/doctor-report?start_date={today}&end_date={today - timedelta(days=1)}",
        headers=auth_headers,
    )
    assert reversed_period.status_code == 422

    unknown_metric = client.get(
        f"/export/doctor-report?start_date={today}&end_date={today}&metrics=unknown",
        headers=auth_headers,
    )
    assert unknown_metric.status_code == 422


def test_doctor_report_rejects_period_over_one_year(client, auth_headers):
    end = date.today()
    start = end - timedelta(days=366)
    response = client.get(
        f"/export/doctor-report?start_date={start}&end_date={end}&metrics=state",
        headers=auth_headers,
    )
    assert response.status_code == 422


def test_doctor_report_does_not_return_unselected_categories(client, auth_headers):
    today = date.today().isoformat()
    response = client.get(
        f"/export/doctor-report?start_date={today}&end_date={today}&metrics=state",
        headers=auth_headers,
    )
    assert response.status_code == 200, response.text
    assert response.json()["data"] == {"state": []}



# --------------------------------------------------------------------------
# Симптомы и фактический приём лекарств
# --------------------------------------------------------------------------


def test_symptom_diary_create_and_list_is_user_scoped(client, auth_headers):
    occurred_at = datetime.now(timezone.utc).isoformat()
    created = client.post(
        "/health-diary/symptoms",
        headers=auth_headers,
        json={
            "symptom": "Головная боль",
            "severity": 6,
            "occurred_at": occurred_at,
            "notes": "После обеда",
        },
    )
    assert created.status_code == 201, created.text
    assert created.json()["symptom"] == "Головная боль"
    assert created.json()["severity"] == 6

    listing = client.get("/health-diary/symptoms", headers=auth_headers)
    assert listing.status_code == 200
    assert len(listing.json()) == 1
    assert listing.json()[0]["id"] == created.json()["id"]



def test_symptom_diary_can_update_record_and_rejects_empty_patch(client, auth_headers):
    created = client.post(
        "/health-diary/symptoms",
        headers=auth_headers,
        json={
            "symptom": "Головная боль",
            "severity": 4,
            "occurred_at": datetime.now(timezone.utc).isoformat(),
            "notes": "До изменения",
        },
    )
    assert created.status_code == 201, created.text
    entry_id = created.json()["id"]

    updated = client.patch(
        f"/health-diary/symptoms/{entry_id}",
        headers=auth_headers,
        json={"symptom": "Мигрень", "severity": 7, "notes": None},
    )
    assert updated.status_code == 200, updated.text
    assert updated.json()["symptom"] == "Мигрень"
    assert updated.json()["severity"] == 7
    assert updated.json()["notes"] is None

    empty_patch = client.patch(
        f"/health-diary/symptoms/{entry_id}",
        headers=auth_headers,
        json={},
    )
    assert empty_patch.status_code == 422



def test_symptom_diary_validates_severity(client, auth_headers):
    response = client.post(
        "/health-diary/symptoms",
        headers=auth_headers,
        json={
            "symptom": "Головокружение",
            "severity": 11,
            "occurred_at": datetime.now(timezone.utc).isoformat(),
        },
    )
    assert response.status_code == 422


def test_medication_intake_is_a_separate_confirmed_record(client, auth_headers):
    response = client.post(
        "/health-diary/medication-intakes",
        headers=auth_headers,
        json={
            "medication_name": "Препарат А",
            "dosage": "1 таблетка",
            "taken_at": datetime.now(timezone.utc).isoformat(),
            "notes": "Принято после еды",
        },
    )
    assert response.status_code == 201, response.text
    body = response.json()
    assert body["medication_name"] == "Препарат А"
    assert body["dosage"] == "1 таблетка"

    listing = client.get("/health-diary/medication-intakes", headers=auth_headers)
    assert listing.status_code == 200
    assert len(listing.json()) == 1
    assert listing.json()[0]["id"] == body["id"]


def test_medication_intake_rejects_another_users_reminder(client, auth_headers, db_session):
    from app.models.health import PillReminder
    from app.models.user import User

    other_user = User(
        email=f"other_{datetime.now(timezone.utc).timestamp()}@example.com",
        hashed_password="not-a-real-hash",
    )
    db_session.add(other_user)
    db_session.commit()
    db_session.refresh(other_user)
    reminder = PillReminder(
        user_id=other_user.id,
        name="Чужое лекарство",
        dosage="1 таблетка",
        time_of_day=datetime.now(timezone.utc).time(),
        is_active=True,
    )
    db_session.add(reminder)
    db_session.commit()
    db_session.refresh(reminder)

    response = client.post(
        "/health-diary/medication-intakes",
        headers=auth_headers,
        json={
            "medication_name": "Препарат",
            "taken_at": datetime.now(timezone.utc).isoformat(),
            "reminder_id": reminder.id,
        },
    )
    assert response.status_code == 404


def test_doctor_report_includes_symptoms_and_confirmed_intakes(client, auth_headers):
    now = datetime.now(timezone.utc)
    today = now.date().isoformat()
    symptom = client.post(
        "/health-diary/symptoms",
        headers=auth_headers,
        json={
            "symptom": "Кашель",
            "severity": 3,
            "occurred_at": now.isoformat(),
        },
    )
    intake = client.post(
        "/health-diary/medication-intakes",
        headers=auth_headers,
        json={
            "medication_name": "Препарат Б",
            "dosage": "5 мг",
            "taken_at": now.isoformat(),
        },
    )
    assert symptom.status_code == 201, symptom.text
    assert intake.status_code == 201, intake.text

    report = client.get(
        f"/export/doctor-report?start_date={today}&end_date={today}"
        "&metrics=symptoms,medication_intakes",
        headers=auth_headers,
    )
    assert report.status_code == 200, report.text
    data = report.json()["data"]
    assert data["symptoms"][0]["symptom"] == "Кашель"
    assert data["medication_intakes"][0]["medication_name"] == "Препарат Б"



# --------------------------------------------------------------------------
# Защищённые временные ссылки на медицинский отчёт
# --------------------------------------------------------------------------


def test_doctor_report_share_returns_report_and_stores_only_token_hash(client, auth_headers, db_session):
    import hashlib
    from urllib.parse import urlparse

    from app.models.doctor_report_share import DoctorReportShare, DoctorReportShareAccess

    today = date.today()
    created = client.post(
        "/export/doctor-report/shares",
        headers=auth_headers,
        json={
            "start_date": today.isoformat(),
            "end_date": today.isoformat(),
            "metrics": ["state", "symptoms"],
            "expires_in_hours": 24,
        },
    )
    assert created.status_code == 201, created.text
    body = created.json()
    token = urlparse(body["share_url"]).path.rsplit("/", 1)[-1]
    assert token
    assert body["metrics"] == ["state", "symptoms"]

    stored = db_session.query(DoctorReportShare).filter_by(id=body["id"]).one()
    assert stored.token_hash == hashlib.sha256(token.encode("utf-8")).hexdigest()
    assert token not in stored.token_hash

    opened = client.get(urlparse(body["share_url"]).path)
    assert opened.status_code == 200, opened.text
    assert opened.json()["selected_metrics"] == ["state", "symptoms"]
    assert opened.headers["cache-control"] == "no-store, private"
    assert opened.headers["referrer-policy"] == "no-referrer"
    assert opened.headers["x-robots-tag"] == "noindex, nofollow"
    assert set(opened.json()["data"]) == {"state", "symptoms"}

    access = db_session.query(DoctorReportShareAccess).filter_by(share_id=stored.id).one()
    assert access.outcome == "allowed"


def test_doctor_report_share_can_be_revoked_and_access_is_audited(client, auth_headers, db_session):
    from urllib.parse import urlparse

    from app.models.doctor_report_share import DoctorReportShareAccess

    today = date.today()
    created = client.post(
        "/export/doctor-report/shares",
        headers=auth_headers,
        json={
            "start_date": today.isoformat(),
            "end_date": today.isoformat(),
            "metrics": ["state"],
        },
    )
    assert created.status_code == 201, created.text
    body = created.json()
    path = urlparse(body["share_url"]).path

    revoked = client.delete(f"/export/doctor-report/shares/{body['id']}", headers=auth_headers)
    assert revoked.status_code == 204

    opened = client.get(path)
    assert opened.status_code == 404
    audit = db_session.query(DoctorReportShareAccess).filter_by(share_id=body["id"]).one()
    assert audit.outcome == "revoked"


def test_doctor_report_share_expires_and_is_audited(client, auth_headers, db_session):
    from urllib.parse import urlparse

    from app.models.doctor_report_share import DoctorReportShare, DoctorReportShareAccess

    today = date.today()
    created = client.post(
        "/export/doctor-report/shares",
        headers=auth_headers,
        json={
            "start_date": today.isoformat(),
            "end_date": today.isoformat(),
            "metrics": ["state"],
            "expires_in_hours": 1,
        },
    )
    assert created.status_code == 201, created.text
    path = urlparse(created.json()["share_url"]).path

    share = db_session.query(DoctorReportShare).filter_by(id=created.json()["id"]).one()
    share.expires_at = datetime.now(timezone.utc) - timedelta(seconds=1)
    db_session.commit()

    opened = client.get(path)
    assert opened.status_code == 404
    audit = db_session.query(DoctorReportShareAccess).filter_by(share_id=share.id).one()
    assert audit.outcome == "expired"


def test_doctor_report_share_management_is_owner_scoped(client, auth_headers, db_session):
    from app.models.user import User

    today = date.today()
    created = client.post(
        "/export/doctor-report/shares",
        headers=auth_headers,
        json={
            "start_date": today.isoformat(),
            "end_date": today.isoformat(),
            "metrics": ["state"],
        },
    )
    assert created.status_code == 201, created.text

    other_user = User(
        email=f"share_other_{datetime.now(timezone.utc).timestamp()}@example.com",
        hashed_password="not-a-real-hash",
    )
    db_session.add(other_user)
    db_session.commit()
    db_session.refresh(other_user)
    from app.core.security import create_access_token

    token = create_access_token({"sub": str(other_user.id)})
    other_headers = {"Authorization": f"Bearer {token}"}

    listing = client.get("/export/doctor-report/shares", headers=other_headers)
    assert listing.status_code == 200
    assert listing.json() == []
    revoke = client.delete(
        f"/export/doctor-report/shares/{created.json()['id']}",
        headers=other_headers,
    )
    assert revoke.status_code == 404


def test_doctor_report_share_rejects_invalid_period_and_metrics(client, auth_headers):
    today = date.today()
    invalid_period = client.post(
        "/export/doctor-report/shares",
        headers=auth_headers,
        json={
            "start_date": today.isoformat(),
            "end_date": (today - timedelta(days=1)).isoformat(),
            "metrics": ["state"],
        },
    )
    assert invalid_period.status_code == 422

    invalid_metrics = client.post(
        "/export/doctor-report/shares",
        headers=auth_headers,
        json={
            "start_date": today.isoformat(),
            "end_date": today.isoformat(),
            "metrics": ["not_a_metric"],
        },
    )
    assert invalid_metrics.status_code == 422


def test_health_diary_rejects_blank_labels(client, auth_headers):
    now = datetime.now(timezone.utc).isoformat()
    symptom = client.post(
        "/health-diary/symptoms",
        headers=auth_headers,
        json={"symptom": "   ", "occurred_at": now},
    )
    medication = client.post(
        "/health-diary/medication-intakes",
        headers=auth_headers,
        json={"medication_name": "   ", "taken_at": now},
    )
    assert symptom.status_code == 422
    assert medication.status_code == 422


def test_medication_intake_snapshots_linked_reminder_details(client, auth_headers, db_session):
    from app.models.health import PillReminder

    user = _current_user(db_session)
    reminder = PillReminder(
        user_id=user.id,
        name="Витамин D",
        dosage="1000 МЕ",
        time_of_day=datetime.now(timezone.utc).time(),
        is_active=True,
    )
    db_session.add(reminder)
    db_session.commit()
    db_session.refresh(reminder)

    response = client.post(
        "/health-diary/medication-intakes",
        headers=auth_headers,
        json={
            "medication_name": "Подменённое название",
            "taken_at": datetime.now(timezone.utc).isoformat(),
            "reminder_id": reminder.id,
        },
    )
    assert response.status_code == 201, response.text
    assert response.json()["medication_name"] == "Витамин D"
    assert response.json()["dosage"] == "1000 МЕ"




def test_health_diary_history_supports_date_range_filters(client, auth_headers):
    now = datetime.now(timezone.utc)
    old = now - timedelta(days=5)
    start = now - timedelta(days=1)
    end = now + timedelta(minutes=1)

    for symptom, occurred_at in (("Старый симптом", old), ("Актуальный симптом", now)):
        response = client.post(
            "/health-diary/symptoms",
            headers=auth_headers,
            json={"symptom": symptom, "occurred_at": occurred_at.isoformat()},
        )
        assert response.status_code == 201, response.text

    for medication, taken_at in (("Старый препарат", old), ("Актуальный препарат", now)):
        response = client.post(
            "/health-diary/medication-intakes",
            headers=auth_headers,
            json={"medication_name": medication, "taken_at": taken_at.isoformat()},
        )
        assert response.status_code == 201, response.text

    params = {"start_at": start.isoformat(), "end_at": end.isoformat()}
    symptoms = client.get("/health-diary/symptoms", headers=auth_headers, params=params)
    intakes = client.get("/health-diary/medication-intakes", headers=auth_headers, params=params)

    assert symptoms.status_code == 200, symptoms.text
    assert [item["symptom"] for item in symptoms.json()] == ["Актуальный симптом"]
    assert intakes.status_code == 200, intakes.text
    assert [item["medication_name"] for item in intakes.json()] == ["Актуальный препарат"]



def test_goals_calendar_nutrition_uses_consumed_calories_and_personal_target(
    client, auth_headers, db_session
):
    from app.models.meal import MealRecord

    user = _current_user(db_session)
    today = date.today()
    _profile(db_session, user.id, target_daily_calories=2000)

    db_session.add(
        MealRecord(
            user_id=user.id,
            meal_type="lunch",
            name="Обед",
            calories=2000,
            protein_g=80,
            fat_g=60,
            carbs_g=240,
            meal_time=datetime.now(timezone.utc),
            source="manual",
        )
    )
    db_session.commit()

    response = client.get(
        f"/dashboard/goals-calendar?year={today.year}&month={today.month}",
        headers=auth_headers,
    )
    assert response.status_code == 200, response.text
    day = next(item for item in response.json()["days"] if item["date"] == today.isoformat())

    assert day["has_consumed_data"] is True
    assert day["calories_consumed"] == 2000
    assert day["nutrition_progress"] == 1.0
    assert day["nutrition_met"] is True


def test_goals_calendar_marks_only_recorded_metrics_as_available(client, auth_headers, db_session):
    from app.models.hydration import HydrationRecord

    user = _current_user(db_session)
    today = date.today()
    db_session.add(
        HydrationRecord(
            user_id=user.id,
            amount_ml=350,
            drink_type="water",
            hydration_factor=1.0,
            record_time=datetime.now(timezone.utc),
            source="manual",
        )
    )
    db_session.commit()

    response = client.get(
        f"/dashboard/goals-calendar?year={today.year}&month={today.month}",
        headers=auth_headers,
    )
    assert response.status_code == 200, response.text
    day = next(item for item in response.json()["days"] if item["date"] == today.isoformat())

    assert day["has_any_data"] is True
    assert day["has_water_data"] is True
    assert day["water_ml"] == 350
    assert day["has_sleep_data"] is False
    assert day["has_steps_data"] is False
    assert day["has_burned_data"] is False
    assert day["has_consumed_data"] is False
