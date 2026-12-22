from fastapi import WebSocketDisconnect
import pytest

from app.core.security import create_access_token


def _access(user):
    return create_access_token({"sub": str(user.id)})


def test_websocket_bearer_header_without_query(client, test_user):
    with client.websocket_connect("/ws", headers={"Authorization": f"Bearer {_access(test_user)}"}) as ws:
        assert ws.receive_json()["type"] == "connected"


def test_websocket_legacy_query_remains_compatible(client, test_user):
    with client.websocket_connect("/ws?token=" + _access(test_user)) as ws:
        assert ws.receive_json()["type"] == "connected"


def test_websocket_inactive_account_rejected(client, test_user, db_session):
    test_user.is_active = False
    db_session.commit()
    with pytest.raises(WebSocketDisconnect) as error:
        with client.websocket_connect("/ws?token=" + _access(test_user)):
            pass
    assert error.value.code == 1008


def test_websocket_does_not_fall_back_to_query_when_header_invalid(client, test_user):
    with pytest.raises(WebSocketDisconnect) as error:
        with client.websocket_connect("/ws?token=" + _access(test_user),
                                      headers={"Authorization": "Bearer invalid"}):
            pass
    assert error.value.code == 1008
