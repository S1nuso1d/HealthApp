from types import SimpleNamespace

import pytest

from app.core.config import settings
from app.llm.llm_client import LLMClient


@pytest.mark.parametrize(("wanted", "models", "ready"), [
    ("qwen2.5:14b", [{"name": "qwen2.5:7b"}], False),
    ("qwen2.5:14b", [{"name": "other:latest"}], False),
    ("qwen2.5:14b", [{"name": "qwen2.5:14b"}], True),
    ("qwen2.5", [{"name": "qwen2.5:latest"}], True),
    ("qwen2.5", [{"name": "qwen2.5"}], True),
    ("qwen2.5", [{"name": "qwen2.5:7b"}], False),
    ("qwen2.5:latest", [{"name": "qwen2.5"}], False),
    ("127.0.0.1:5000/org/model", [{"name": "127.0.0.1:5000/org/model:latest"}], True),
    ("qwen2.5:14b", [{"model": "qwen2.5:14b"}], True),
    ("qwen2.5:14b", [None, "bad", {"name": 1}, {"name": "qwen2.5:14b"}], True),
    ("qwen2.5:14b", [None, {"name": 1}], False),
    ("qwen2.5:14b", {"name": "qwen2.5:14b"}, False),
])
def test_configured_ollama_model_must_be_available(monkeypatch, wanted, models, ready):
    monkeypatch.setattr(settings, "LLM_ENABLED", True)
    monkeypatch.setattr(settings, "LLM_PROVIDER", "ollama")

    def get(url, timeout):
        assert url == "http://ollama.invalid/api/tags"
        assert timeout == 8
        return SimpleNamespace(status_code=200, json=lambda: {"models": models})

    monkeypatch.setattr("app.llm.llm_client.requests.get", get)
    result, _ = LLMClient("http://ollama.invalid/api/chat", wanted, 60).check_availability()
    assert result is ready
