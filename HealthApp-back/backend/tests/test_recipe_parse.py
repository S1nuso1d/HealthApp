import json

from app.core.config import settings
from app.core.security import create_access_token
from app.llm.llm_client import LLMClient, LLMClientError

PATH = "/meal-planning/recipes/parse"
SOURCE = "Porridge\nServes 2\n100 g oats\nMilk\nStir for 3 minutes."
MODEL = {"title":"Porridge","description":None,"servings":2,"meal_categories":[],
         "ingredients":[{"name":"oats","amount":100,"unit":"g"},{"name":"Milk","amount":55,"unit":"ml"},
                        {"name":"Mango","amount":1,"unit":None}],
         "steps":[{"text":"Stir for 3 minutes.","timer_seconds":180},{"text":"Chill overnight","timer_seconds":99}]}


def bearer(user):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(user.id)})}"}


def local(monkeypatch, provider="ollama", url="http://127.0.0.1:11434"):
    monkeypatch.setattr(settings, "LLM_ENABLED", True)
    monkeypatch.setattr(settings, "LLM_PROVIDER", provider)
    monkeypatch.setattr(settings, "LLM_BASE_URL", url)
    monkeypatch.setattr(LLMClient, "check_local_model", lambda self: True)


def test_draft_only_grounded_and_owner_auth(client, test_user, monkeypatch):
    local(monkeypatch)
    def generate(self, prompt, **kwargs):
        assert prompt == SOURCE
        assert kwargs["json_mode"] is True
        assert kwargs["local_only"] is True
        assert "data" in kwargs["system_prompt"]
        return json.dumps(MODEL)
    monkeypatch.setattr(LLMClient, "generate", generate)
    assert client.post(PATH, json={"text": SOURCE}).status_code == 401
    auth = bearer(test_user)
    response = client.post(PATH, headers=auth, json={"text": SOURCE})
    assert response.status_code == 200
    draft = response.json()
    assert draft["servings"] == 2
    assert draft["ingredients"] == [{"name":"oats","amount":100,"unit":"g"},
                                    {"name":"Milk","amount":None,"unit":None}]
    assert draft["steps"] == [{"text":"Stir for 3 minutes.","timer_seconds":180}]
    assert draft["warnings"]
    assert client.get("/meal-planning/recipes", headers=auth).status_code == 200


def test_rejects_nonlocal_bad_input_and_bad_provider_output(client, test_user, monkeypatch):
    auth = bearer(test_user)
    local(monkeypatch, url="http://127.0.0.1.attacker.invalid:11434")
    def malformed(self, *args, **kwargs):
        return "not-json"
    monkeypatch.setattr(LLMClient, "generate", malformed)
    assert client.post(PATH, headers=auth, json={"text": SOURCE}).status_code == 503
    local(monkeypatch, provider="openai")
    assert client.post(PATH, headers=auth, json={"text": SOURCE}).status_code == 503
    local(monkeypatch)
    assert client.post(PATH, headers=auth, json={"text": " "}).status_code == 422
    assert client.post(PATH, headers=auth, json={"text": "x"*6001}).status_code == 422
    assert client.post(PATH, headers=auth, json={"text": SOURCE}).status_code == 502
    def unavailable(self, *args, **kwargs):
        raise LLMClientError("internal detail")
    monkeypatch.setattr(LLMClient, "generate", unavailable)
    response = client.post(PATH, headers=auth, json={"text": SOURCE})
    assert response.status_code == 503 and "internal detail" not in response.text



def test_russian_quantities_keep_literal_values(client, monkeypatch, test_user, db_session):
    from app.models.personal_recipe import PersonalRecipe
    local(monkeypatch)
    monkeypatch.setattr(LLMClient, "generate", lambda *args, **kwargs: json.dumps({
        "title":"Яблочная каша", "servings":2,
        "ingredients":[{"name":"Яблоко","amount":180,"unit":"г"}],
        "steps":[{"text":"Варите 5 минут.","timer_seconds":300}],
    }))
    response = client.post(PATH, headers=bearer(test_user), json={
        "text": "Яблочная каша\nПорций: 2\nЯблоко — 180 г\nВарите 5 минут."
    })
    assert response.status_code == 200 and response.json()["servings"] == 2
    assert response.json()["ingredients"] == [{"name":"Яблоко","amount":180,"unit":"г"}]
    assert response.json()["steps"][0]["timer_seconds"] == 300
    assert db_session.query(PersonalRecipe).filter_by(user_id=test_user.id).count() == 0


def test_local_transport_pins_literal_and_disables_proxy_and_redirect(monkeypatch):
    from types import SimpleNamespace
    monkeypatch.setattr(settings, "LLM_ENABLED", True)
    monkeypatch.setattr(settings, "LLM_PROVIDER", "ollama")
    class Session:
        trust_env = True
        def __enter__(self):
            return self
        def __exit__(self, *exc):
            return None
        def get(self, url, *, timeout, allow_redirects):
            assert url == "http://127.0.0.1:11434/api/tags"
            assert not allow_redirects and not self.trust_env
            return SimpleNamespace(status_code=200, json=lambda: {"models":[{"name":"recipe:latest","size":1}]})
        def post(self, url, *, json, headers, timeout, allow_redirects):
            assert url == "http://127.0.0.1:11434/api/chat"
            assert not allow_redirects and not self.trust_env
            assert json["model"] == "recipe"
            return SimpleNamespace(status_code=302, text="ignored redirect")

    monkeypatch.setattr("app.llm.llm_client.requests.Session", Session)
    client = LLMClient(base_url="http://localhost:11434/api/generate", model_name="recipe")
    assert client.check_local_model()
    assert not LLMClient(base_url=client.base_url, model_name="recipe:cloud").check_local_model()
    import pytest
    with pytest.raises(LLMClientError):
        client.generate("recipe text", json_mode=True, local_only=True)
