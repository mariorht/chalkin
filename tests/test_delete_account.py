"""Account deletion tests."""
from app.models.refresh_token import RefreshToken
from app.models.user import User


def _login(client):
    return client.post(
        "/api/auth/login",
        json={"email": "test@example.com", "password": "testpass123"},
    ).json()


def test_delete_requires_password(client, test_user):
    data = _login(client)
    response = client.request(
        "DELETE",
        "/api/auth/me",
        json={"password": "wrong", "confirmation": "ELIMINAR"},
        headers={"Authorization": f"Bearer {data['access_token']}"},
    )
    assert response.status_code == 400


def test_delete_requires_typed_confirmation(client, test_user):
    data = _login(client)
    response = client.request(
        "DELETE",
        "/api/auth/me",
        json={"password": "testpass123", "confirmation": "borrar"},
        headers={"Authorization": f"Bearer {data['access_token']}"},
    )
    assert response.status_code == 400


def test_delete_account_removes_user_and_sessions(client, test_user, db):
    data = _login(client)
    response = client.request(
        "DELETE",
        "/api/auth/me",
        json={"password": "testpass123", "confirmation": "ELIMINAR"},
        headers={"Authorization": f"Bearer {data['access_token']}"},
    )
    assert response.status_code == 204
    assert db.query(User).filter(User.id == test_user.id).first() is None
    assert db.query(RefreshToken).filter(RefreshToken.user_id == test_user.id).count() == 0
    assert client.post(
        "/api/auth/login",
        json={"email": "test@example.com", "password": "testpass123"},
    ).status_code == 401
