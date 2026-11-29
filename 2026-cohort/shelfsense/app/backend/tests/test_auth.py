"""
Authentication, session, and security tests.

Covers:
- Local sign-in and registration (development path).
- Google token verification and account shop creation/reuse.
- Logout revokes the session immediately.
- Session revocation endpoint removes all sessions for a user.
- Disabled user is rejected on subsequent requests.
- Production safety guard: LOCAL_AUTH must not be enabled against a
  non-local/demo Google Cloud project.
"""
from __future__ import annotations

from datetime import date, timedelta

import pytest
from fastapi.testclient import TestClient

from app.auth import Identity
from app.config import Settings
from app.db import Database
from app.main import create_app


# ---------------------------------------------------------------------------
# Fixtures
# ---------------------------------------------------------------------------


def _make_local_client(tmp_path, local_auth: bool = True, project: str = "shelfsense-local"):
    settings = Settings(
        database_path=tmp_path / "auth_test.sqlite3",
        google_client_id="test-client",
        local_auth=local_auth,
        session_days=30,
        google_cloud_project=project,
    )
    database = Database(settings.database_path)
    database.initialize()
    database.allowlist_user("alice@example.com", "shop-alice", "Alice's Shop")

    def verify(token: str, audience: str) -> Identity:
        if token == "valid-alice-token-must-be-long":
            return Identity(email="alice@example.com", email_verified=True)
        if token == "valid-new-user-token-value":
            return Identity(email="new@example.com", email_verified=True)
        if token == "unverified-test-token-value":
            return Identity(email="alice@example.com", email_verified=False)
        raise ValueError("Invalid token")

    app = create_app(settings, database, verify)
    return TestClient(app)


# ---------------------------------------------------------------------------
# Local sign-in
# ---------------------------------------------------------------------------


def test_local_login_issues_session_token(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post("/auth/local", json={"email": "alice@example.com"})
    assert response.status_code == 200
    body = response.json()
    assert body["token"]
    assert body["user"]["shopId"] == "shop-alice"
    assert body["user"]["email"] == "alice@example.com"


def test_local_login_rejects_unknown_email(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post("/auth/local", json={"email": "nobody@example.com"})
    assert response.status_code == 403


def test_local_login_rejects_invalid_email_format(tmp_path):
    client = _make_local_client(tmp_path)
    assert client.post("/auth/local", json={"email": "not-an-email"}).status_code == 422
    assert client.post("/auth/local", json={"email": ""}).status_code == 422


def test_local_login_disabled_returns_404(tmp_path):
    """When LOCAL_AUTH is off the /auth/local endpoint must return 404."""
    client = _make_local_client(tmp_path, local_auth=False)
    response = client.post("/auth/local", json={"email": "alice@example.com"})
    assert response.status_code == 404


def test_google_login_accepts_configured_native_client_audience(tmp_path):
    settings = Settings(
        database_path=tmp_path / "multi-client.sqlite3",
        google_client_id="web-client",
        google_client_ids=("web-client", "ios-client", "android-client"),
        local_auth=False,
        google_cloud_project="production-project",
    )
    database = Database(settings.database_path)
    database.initialize()
    database.allowlist_user("alice@example.com", "shop-alice", "Alice's Shop")
    seen_audiences = []

    def verify(token: str, audience: str) -> Identity:
        seen_audiences.append(audience)
        if token == "valid-ios-token-for-shelf" and audience == "ios-client":
            return Identity(email="alice@example.com", email_verified=True)
        raise ValueError("Invalid token audience")

    with TestClient(create_app(settings, database, verify)) as client:
        response = client.post(
            "/auth/google",
            json={"idToken": "valid-ios-token-for-shelf"},
        )

    assert response.status_code == 200
    assert seen_audiences == ["web-client", "ios-client"]


# ---------------------------------------------------------------------------
# Local registration
# ---------------------------------------------------------------------------


def test_local_register_creates_new_shop_and_signs_in(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post(
        "/auth/local/register",
        json={"email": "new@example.com", "shopName": "New Shop"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["token"]
    assert "new" in body["user"]["shopId"]


def test_local_register_rejects_duplicate_email(tmp_path):
    client = _make_local_client(tmp_path)
    client.post(
        "/auth/local/register",
        json={"email": "new2@example.com", "shopName": "Shop One"},
    )
    response = client.post(
        "/auth/local/register",
        json={"email": "new2@example.com", "shopName": "Shop Two"},
    )
    assert response.status_code == 409


def test_local_register_validates_shop_name(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post(
        "/auth/local/register",
        json={"email": "badname@example.com", "shopName": ""},
    )
    assert response.status_code == 422


# ---------------------------------------------------------------------------
# Logout and session revocation
# ---------------------------------------------------------------------------


def test_logout_revokes_session(tmp_path):
    client = _make_local_client(tmp_path)
    login = client.post("/auth/local", json={"email": "alice@example.com"})
    headers = {"Authorization": f"Bearer {login.json()['token']}"}
    assert client.get("/products", headers=headers).status_code == 200
    assert client.post("/auth/logout", headers=headers).status_code == 204
    assert client.get("/products", headers=headers).status_code == 401


def test_logout_without_token_is_safe(tmp_path):
    client = _make_local_client(tmp_path)
    # Should not raise — missing bearer just results in 204 (no-op).
    response = client.post("/auth/logout")
    assert response.status_code == 204


def test_revoke_sessions_removes_all_tokens_for_user(tmp_path):
    client = _make_local_client(tmp_path)
    # Create two sessions.
    h1_token = client.post("/auth/local", json={"email": "alice@example.com"}).json()["token"]
    h2_token = client.post("/auth/local", json={"email": "alice@example.com"}).json()["token"]
    h1 = {"Authorization": f"Bearer {h1_token}"}
    h2 = {"Authorization": f"Bearer {h2_token}"}
    assert client.get("/products", headers=h1).status_code == 200
    assert client.get("/products", headers=h2).status_code == 200
    # Revoke all sessions for alice using the first session's token.
    revoke = client.post("/auth/sessions/revoke", headers=h1, json={"email": "alice@example.com"})
    assert revoke.status_code == 200
    assert revoke.json()["revoked"] >= 2
    # Both sessions should now be invalid.
    assert client.get("/products", headers=h1).status_code == 401
    assert client.get("/products", headers=h2).status_code == 401


# ---------------------------------------------------------------------------
# Google sign-in guards
# ---------------------------------------------------------------------------


def test_google_login_rejects_unverified_email(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post("/auth/google", json={"idToken": "unverified-test-token-value"})
    assert response.status_code == 401


def test_google_login_rejects_invalid_token(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post("/auth/google", json={"idToken": "bad-token-value-must-be-long"})
    assert response.status_code == 401


def test_google_login_rejects_google_user_outside_allowlist(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post(
        "/auth/google",
        json={"idToken": "valid-new-user-token-value", "shopName": "New Shop"},
    )
    assert response.status_code == 403
    assert "new@example.com" not in {entry.email for entry in client.app.state.identity.list_allowlist()}


def test_google_login_uses_existing_shop_instead_of_renaming_it(tmp_path):
    client = _make_local_client(tmp_path)
    response = client.post(
        "/auth/google",
        json={"idToken": "valid-alice-token-must-be-long", "shopName": "Different Shop"},
    )
    assert response.status_code == 200
    assert response.json()["user"]["shopName"] == "Alice's Shop"
    assert response.json()["user"]["shopId"] == "shop-alice"


def test_disabled_google_account_cannot_create_a_new_shop(tmp_path):
    settings = Settings(
        database_path=tmp_path / "disabled-google.sqlite3",
        google_client_id="test-client",
        local_auth=False,
        google_cloud_project="production-project",
    )
    database = Database(settings.database_path)
    database.initialize()
    database.allowlist_user("alice@example.com", "shop-alice", "Alice's Shop")
    database.disable_allowlisted_user("alice@example.com")

    def verify(token: str, audience: str) -> Identity:
        return Identity(email="alice@example.com", email_verified=True)

    client = TestClient(create_app(settings, database, verify))
    response = client.post(
        "/auth/google",
        json={"idToken": "valid-alice-token-must-be-long", "shopName": "Replacement Shop"},
    )
    assert response.status_code == 403


# ---------------------------------------------------------------------------
# Disabled user is rejected
# ---------------------------------------------------------------------------


def test_disabled_user_cannot_access_data(tmp_path):
    client = _make_local_client(tmp_path)
    login = client.post("/auth/local", json={"email": "alice@example.com"})
    headers = {"Authorization": f"Bearer {login.json()['token']}"}
    # Disable Alice's account directly against the database.
    settings = Settings(
        database_path=tmp_path / "auth_test.sqlite3",
        google_client_id="test-client",
        local_auth=True,
        session_days=30,
    )
    database = Database(settings.database_path)
    database.initialize()
    database.disable_allowlisted_user("alice@example.com")
    assert client.get("/products", headers=headers).status_code == 401


# ---------------------------------------------------------------------------
# Production safety guard
# ---------------------------------------------------------------------------


def test_local_auth_enabled_against_production_project_raises(tmp_path):
    """
    Creating an app with LOCAL_AUTH=true against a non-local project must raise
    at startup to prevent accidentally exposing password-free login in production.
    """
    from app.auth import _assert_local_auth_safe

    # Non-local project IDs must be rejected.
    with pytest.raises(ValueError, match="production"):
        _assert_local_auth_safe(local_auth=True, project="my-production-project-123")

    # Explicitly local/demo project IDs must be allowed.
    _assert_local_auth_safe(local_auth=True, project="shelfsense-local")
    _assert_local_auth_safe(local_auth=True, project="demo")
    _assert_local_auth_safe(local_auth=True, project="test")
    _assert_local_auth_safe(local_auth=True, project="localdev")

    # LOCAL_AUTH=false is always safe regardless of project.
    _assert_local_auth_safe(local_auth=False, project="my-production-project-123")


# ---------------------------------------------------------------------------
# Demo account login
# ---------------------------------------------------------------------------


def test_demo_login_endpoint(tmp_path):
    """POST /auth/demo must sign into the demo shop with seeded data."""
    client = _make_local_client(tmp_path)
    response = client.post("/auth/demo")
    assert response.status_code == 200
    body = response.json()
    assert body["token"]
    assert body["user"]["email"] == "demo@shelfsense.app"
    assert body["user"]["shopId"] == "shop-demo"
    assert "Demo" in body["user"]["shopName"]

    # Verify session allows data access and returns seeded products and cards
    headers = {"Authorization": f"Bearer {body['token']}"}
    products = client.get("/products", headers=headers)
    assert products.status_code == 200
    assert len(products.json()) == 5

    snapshot = client.get("/snapshot", headers=headers)
    assert snapshot.status_code == 200
    assert len(snapshot.json()["cards"]) > 0

    second_login = client.post("/auth/demo")
    assert second_login.status_code == 200
    second_headers = {"Authorization": f"Bearer {second_login.json()['token']}"}
    assert second_login.json()["user"]["shopId"] == body["user"]["shopId"]

    today_card = next(card for card in snapshot.json()["cards"] if card["date"] == date.today().isoformat())
    decision = client.post(
        "/decisions",
        headers=headers,
        json={"requestId": "demo-shared-click-001", "cardId": today_card["id"], "decision": "approve"},
    )
    assert decision.status_code == 200
    second_snapshot = client.get("/snapshot", headers=second_headers).json()
    assert any(item["requestId"] == "demo-shared-click-001" for item in second_snapshot["decisions"])

    from_date = (date.today() - timedelta(days=27)).isoformat()
    metrics = client.get(f"/metrics?from={from_date}&to={date.today().isoformat()}", headers=second_headers)
    assert metrics.status_code == 200
    assert len(metrics.json()["days"]) >= 20

