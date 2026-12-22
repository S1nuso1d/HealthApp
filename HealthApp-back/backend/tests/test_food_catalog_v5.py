import asyncio

import httpx

from app.services import openfoodfacts_client as off
from app.services import food_catalog_service as catalog


def test_normalization_keeps_zero_and_rejects_unspecified_basis():
    item = off._normalize_product({"nutriments": {
        "energy-kcal": 42, "proteins_100g": 0, "fat_100g": 0,
        "carbohydrates_100g": 0,
    }}, "1")
    assert item["calories_100g"] is None
    assert item["protein_g_100g"] == 0
    assert not item["is_complete"]


def test_off_search_caches_and_limits_outbound(monkeypatch):
    calls = []
    real_client = httpx.AsyncClient
    monkeypatch.setitem(off._budgets, "search", type(off._budgets["search"])())

    def responder(request):
        calls.append(request)
        return httpx.Response(200, json={"products": []})

    def client(**kwargs):
        return real_client(transport=httpx.MockTransport(responder), **kwargs)

    monkeypatch.setattr(off.httpx, "AsyncClient", client)

    async def check():
        await off.search_products(" Test SEARCH ")
        await off.search_products("test search")
        for i in range(10):
            await off.search_products(f"test {i}")
        assert len(calls) == 10

    asyncio.run(check())


def test_search_pagination_preserves_distinct_same_named_products(client, auth_headers, monkeypatch):
    async def look_up(_query):
        return [
            {"name": "Same product", "barcode": "4006381333931"},
            {"name": "Same product", "barcode": "5901234123457"},
            {"name": "Duplicate", "barcode": "4006381333931"},
        ]

    monkeypatch.setattr(catalog.openfoodfacts_client, "search_products", look_up)
    url = "/meal/foods/search?q=Same+product"
    first = client.get(url + "&limit=1", headers=auth_headers).json()
    second = client.get(url + "&limit=1&offset=1", headers=auth_headers).json()
    assert [row["barcode"] for row in first["items"]] == ["4006381333931"]
    assert [row["barcode"] for row in second["items"]] == ["5901234123457"]
    assert first["has_more"] is True
    assert second["has_more"] is False




def test_local_only_does_not_query_provider(client, auth_headers, monkeypatch):
    async def unexpected(_query):
        raise AssertionError("Local-only must not call OFF")

    monkeypatch.setattr(catalog.openfoodfacts_client, "search_products", unexpected)
    response = client.get("/meal/foods/search?q=milk&remote=false", headers=auth_headers)
    assert response.status_code == 200
    assert response.json()["remote_status"] == "local_only"


def test_failed_off_reply_is_not_cached(monkeypatch):
    calls = []
    real_client = httpx.AsyncClient
    fresh_budget = type(off._budgets["search"])()
    monkeypatch.setitem(off._budgets, "search", fresh_budget)

    def responder(request):
        calls.append(request)
        return httpx.Response(503) if len(calls) <= 2 else httpx.Response(200, json={"products": []})

    def client(**kwargs):
        return real_client(transport=httpx.MockTransport(responder), **kwargs)

    monkeypatch.setattr(off.httpx, "AsyncClient", client)

    async def check():
        assert (await off.search_products("provider outage test")).status == "unavailable"
        assert (await off.search_products("provider outage test")).status == "success"
        assert len(calls) == 4

    asyncio.run(check())




def test_local_search_casefolds_russian_and_treats_percent_as_literal(client, auth_headers):
    for name in ("КЕФИР 1%", "Кефир 2"):
        result = client.post("/meal/foods/catalog", data={"name": name}, headers=auth_headers)
        assert result.status_code == 200
    response = client.get("/meal/foods/search", params={"q": "кефир 1%", "remote": "false"}, headers=auth_headers)
    assert [item["name"] for item in response.json()["items"]] == ["КЕФИР 1%"]


def test_search_result_is_reused_by_barcode(monkeypatch):
    calls = []
    real_client = httpx.AsyncClient
    monkeypatch.setitem(off._budgets, "search", type(off._budgets["search"])())

    def responder(request):
        calls.append(request)
        return httpx.Response(200, json={"products": [{"code": "4006381333931", "product_name": "Test item"},
                                                       {"code": "5901234123457", "product_name": "Other item"}]})

    def client(**kwargs):
        return real_client(transport=httpx.MockTransport(responder), **kwargs)

    monkeypatch.setattr(off.httpx, "AsyncClient", client)

    async def check():
        await off.search_products("unique gtin reuse check")
        assert (await off.fetch_product_by_barcode("4006381333931"))["name"] == "Test item"
        assert len(calls) == 1

    asyncio.run(check())



def test_stale_complete_flag_does_not_prevent_barcode_repair(client, auth_headers, db_session, monkeypatch):
    from app.models.food_catalog import FoodCatalogItem

    code = "4006381333931"
    db_session.add(FoodCatalogItem(
        barcode=code, name="Existing correction", calories_100g=42, protein_g_100g=1,
        fat_g_100g=None, carbs_g_100g=2, source="user", is_complete=True,
    ))
    db_session.commit()

    async def lookup(_code):
        return {
            "barcode": code, "name": "Provider name", "source": "openfoodfacts",
            "calories_100g": 55, "protein_g_100g": 5, "fat_g_100g": 0, "carbs_g_100g": 7,
        }

    monkeypatch.setattr(catalog.openfoodfacts_client, "fetch_product_by_barcode", lookup)
    result = client.get(f"/meal/foods/barcode/{code}", headers=auth_headers).json()
    assert result["fat_g_100g"] == 0
    assert result["calories_100g"] == 42
    assert result["name"] == "Existing correction"
    assert result["is_complete"] is True



def test_off_does_not_invent_name_for_malformed_hit(monkeypatch):
    calls = []
    real_client = httpx.AsyncClient
    monkeypatch.setitem(off._budgets, "search", type(off._budgets["search"])())

    def responder(request):
        calls.append(request)
        return httpx.Response(200, json={"products": [{"code": "4006381333931"}]})

    def client(**kwargs):
        return real_client(transport=httpx.MockTransport(responder), **kwargs)

    monkeypatch.setattr(off.httpx, "AsyncClient", client)

    async def check():
        for _ in range(2):
            result = await off.search_products("missing product name")
            assert not result and result.status == "unavailable"
        assert len(calls) == 4

    asyncio.run(check())

def test_catalog_ranks_russian_exact_and_safe_single_typo(client, auth_headers):
    for name in ("Биойогурт", "Йогурт", "Йогурт натуральный", "Свёкла"):
        assert client.post("/meal/foods/catalog", data={"name": name}, headers=auth_headers).status_code == 200
    def results(q):
        return client.get("/meal/foods/search", params={"q": q, "remote": "false"}, headers=auth_headers).json()["items"]
    assert [item["name"] for item in results("йогурт")][:3] == ["Йогурт", "Йогурт натуральный", "Биойогурт"]
    assert [item["name"] for item in results("свекла")] == ["Свёкла"]
    assert [item["name"] for item in results("йогрут")][:2] == ["Йогурт", "Йогурт натуральный"]
    assert not results("йогрп")



def test_catalog_pages_are_disjoint_and_rank_exact_before_recent(client, auth_headers, db_session):
    from app.models.food_catalog import FoodCatalogItem

    db_session.add_all([FoodCatalogItem(name=f"Paged food {n:02d}", source="user") for n in range(24)])
    db_session.add(FoodCatalogItem(name="Paged food", source="user"))
    db_session.commit()

    def page(offset, limit=20):
        response = client.get("/meal/foods/search", params={
            "q": "Paged food", "remote": "false", "offset": offset, "limit": limit,
        }, headers=auth_headers)
        assert response.status_code == 200
        return response.json()

    first = page(0)
    second = page(20)
    assert first["items"][0]["name"] == "Paged food"
    assert (len(first["items"]), len(second["items"])) == (20, 5)
    assert first["has_more"] and not second["has_more"]
    assert {row["id"] for row in first["items"]}.isdisjoint(row["id"] for row in second["items"])
    assert page(20) == second



def test_catalog_explicit_search_broadens_sparse_russian_results(client, auth_headers, db_session, monkeypatch):
    from app.models.food_catalog import FoodCatalogItem

    db_session.add(FoodCatalogItem(name="Молоко местное", barcode="4006381333931", source="user"))
    db_session.commit()
    calls = []
    real_client = httpx.AsyncClient
    monkeypatch.setitem(off._budgets, "search", type(off._budgets["search"])())

    def responder(request):
        calls.append(request.url.host)
        product = {"code": "4006381333931", "product_name": "Молоко местное"}
        products = [product] if request.url.host.startswith("ru.") else [
            product, {"code": "5901234123457", "product_name": "Молоко второе"},
            {"code": "3017620422003", "product_name": "Молоко третье"},
        ]
        return httpx.Response(200, json={"products": products})

    def remote_client(**kwargs):
        return real_client(transport=httpx.MockTransport(responder), **kwargs)

    monkeypatch.setattr(off.httpx, "AsyncClient", remote_client)
    endpoint = "/meal/foods/search"
    local = client.get(endpoint, params={"q": "молоко", "remote": "false"}, headers=auth_headers).json()
    assert len(local["items"]) == 1
    assert calls == []
    remote = client.get(endpoint, params={"q": "молоко", "remote": "true"}, headers=auth_headers).json()
    assert [row["barcode"] for row in remote["items"]] == ["4006381333931", "5901234123457", "3017620422003"]
    assert calls == ["ru.openfoodfacts.org", "world.openfoodfacts.org"]
