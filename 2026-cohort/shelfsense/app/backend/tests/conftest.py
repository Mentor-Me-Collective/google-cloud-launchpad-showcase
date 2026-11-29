from __future__ import annotations

from datetime import UTC, date, datetime

import pytest
from fastapi.testclient import TestClient

from app.auth import Identity
from app.config import Settings
from app.db import Database
from app.main import create_app


@pytest.fixture
def database(tmp_path):
    database = Database(tmp_path / "test.sqlite3")
    database.initialize()
    database.allowlist_user("owner@example.com", "shop-1", "Test Shop")
    database.allowlist_user("other@example.com", "shop-2", "Other Shop")
    return database


@pytest.fixture
def client(database, tmp_path):
    def verify(token: str, audience: str) -> Identity:
        assert audience == "test-client"
        if token not in {
            "owner-test-google-id-token",
            "other-test-google-id-token",
            "outsider-test-google-id-token",
            "unverified-test-google-id-token",
        }:
            raise ValueError("Invalid token")
        if token.startswith("unverified"):
            return Identity(email="owner@example.com", email_verified=False)
        if token.startswith("outsider"):
            return Identity(email="outsider@example.com", email_verified=True)
        email = "owner@example.com" if token.startswith("owner") else "other@example.com"
        return Identity(email=email, email_verified=True)

    settings = Settings(
        database_path=tmp_path / "test.sqlite3",
        google_client_id="test-client",
        session_days=30,
    )
    application = create_app(settings, database, verify)
    with TestClient(application) as test_client:
        yield test_client


@pytest.fixture
def auth_headers(client):
    response = client.post("/auth/google", json={"idToken": "owner-test-google-id-token"})
    assert response.status_code == 200
    return {"Authorization": f"Bearer {response.json()['token']}"}


@pytest.fixture
def today():
    return date.today()
