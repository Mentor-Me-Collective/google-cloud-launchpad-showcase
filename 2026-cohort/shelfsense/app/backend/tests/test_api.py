from datetime import date, timedelta

import pytest


def login(client, token="owner-test-google-id-token"):
    response = client.post("/auth/google", json={"idToken": token})
    assert response.status_code == 200
    return {"Authorization": f"Bearer {response.json()['token']}"}


def create_stock_check(client, headers, product_id="p-bread", units=3, request_id="stock-req-0001"):
    today = date.today()
    return client.post(
        "/stock-checks",
        headers=headers,
        json={
            "requestId": request_id,
            "productId": product_id,
            "units": units,
            "expiryDate": (today + timedelta(days=2)).isoformat(),
            "date": today.isoformat(),
            "labelReadBy": "manual",
        },
    )


def create_card(client, headers):
    today = date.today().isoformat()
    stock = create_stock_check(client, headers)
    assert stock.status_code == 200
    cards = client.post("/cards/generate", headers=headers, json={"date": today})
    assert cards.status_code == 200
    assert cards.json()
    return cards.json()[0]


def test_health_is_public_and_data_requires_auth(client):
    assert client.get("/health").json() == {"status": "ok"}
    assert client.get("/products").status_code == 401


def test_google_login_requires_verified_google_identity_and_loads_existing_shop(client):
    assert client.post("/auth/google", json={"idToken": "bad-google-id-token-value"}).status_code == 401
    assert client.post("/auth/google", json={"idToken": "outsider-test-google-id-token"}).status_code == 403
    assert client.post("/auth/google", json={"idToken": "unverified-test-google-id-token"}).status_code == 401
    login_response = client.post("/auth/google", json={"idToken": "owner-test-google-id-token"})
    assert login_response.status_code == 200
    assert login_response.json()["user"]["shopId"] == "shop-1"
    assert login_response.json()["expiresAt"]


def test_logout_revokes_the_api_session(client):
    headers = login(client)
    assert client.get("/products", headers=headers).status_code == 200
    assert client.post("/auth/logout", headers=headers).status_code == 204
    assert client.get("/products", headers=headers).status_code == 401


def test_expired_session_is_rejected(client, database, auth_headers):
    from app.db import hash_token

    token = auth_headers["Authorization"].removeprefix("Bearer ")
    with database.connection() as connection:
        connection.execute(
            "UPDATE sessions SET expires_at = ? WHERE token_hash = ?",
            ("2000-01-01T00:00:00+00:00", hash_token(token)),
        )
    assert client.get("/products", headers=auth_headers).status_code == 401


def test_allowlist_removal_revokes_existing_sessions(client, database, auth_headers):
    assert database.disable_allowlisted_user("owner@example.com")
    assert client.get("/products", headers=auth_headers).status_code == 401


def test_each_request_rechecks_current_allowlist_membership(client, database, auth_headers):
    with database.transaction() as connection:
        connection.execute("DELETE FROM allowlist WHERE email = ?", ("owner@example.com",))
    assert client.get("/products", headers=auth_headers).status_code == 401


def test_v12_cards_return_discount_and_order_84_for_yoghurt(client, auth_headers, monkeypatch):
    from app.config import Settings

    card_date = date(2026, 3, 2)
    monkeypatch.setattr(Settings, "local_date", lambda self: card_date)
    stock = client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "yoghurt-stock-001",
            "productId": "p-yoghurt",
            "units": 40,
            "expiryDate": (card_date + timedelta(days=1)).isoformat(),
            "date": card_date.isoformat(),
            "labelReadBy": "manual",
        },
    )
    assert stock.status_code == 200

    response = client.post("/cards/generate", headers=auth_headers, json={"date": card_date.isoformat()})
    assert response.status_code == 200
    yoghurt = next(card for card in response.json() if card["productId"] == "p-yoghurt")
    assert yoghurt["action"] == "DISCOUNT"
    assert yoghurt["discountPct"] == 20
    assert yoghurt["quantity"] == 84


def test_sqlite_demo_is_shared_and_preloads_synthetic_impact_history(client):
    first = client.post("/auth/demo")
    assert first.status_code == 200
    first_headers = {"Authorization": f"Bearer {first.json()['token']}"}

    today = date.today()
    metrics = client.get(
        f"/metrics?from={(today - timedelta(days=27)).isoformat()}&to={today.isoformat()}",
        headers=first_headers,
    )
    assert metrics.status_code == 200
    assert metrics.json()["provenance"] == "synthetic"
    assert len(metrics.json()["days"]) >= 20

    second = client.post("/auth/demo")
    assert second.status_code == 200
    assert second.json()["user"]["shopId"] == first.json()["user"]["shopId"]


def test_stock_validation_bounds_and_retry_is_idempotent(client, auth_headers):
    below_zero = create_stock_check(client, auth_headers, units=-1)
    too_many = create_stock_check(client, auth_headers, units=501)
    assert below_zero.status_code == 422
    assert too_many.status_code == 422

    first = create_stock_check(client, auth_headers, units=0)
    second = create_stock_check(client, auth_headers, units=0)
    assert first.status_code == second.status_code == 200
    assert first.json() == second.json()
    assert first.json()["units"] == 0
    boundary = create_stock_check(client, auth_headers, units=500, request_id="stock-req-0003")
    assert boundary.status_code == 200


def test_same_day_stock_checks_replace_the_current_value_and_retries_are_safe(client, auth_headers):
    first = create_stock_check(client, auth_headers, units=2, request_id="stock-req-0005")
    second = create_stock_check(client, auth_headers, units=4, request_id="stock-req-0006")
    retry = create_stock_check(client, auth_headers, units=4, request_id="stock-req-0006")
    assert first.status_code == second.status_code == retry.status_code == 200
    assert second.json() == retry.json()
    checks = client.get("/snapshot", headers=auth_headers).json()["stockChecks"]
    assert len(checks) == 1
    assert checks[0]["units"] == 4


def test_stock_expiry_rejects_dates_beyond_60_days(client, auth_headers):
    expiry = date.today() + timedelta(days=61)
    response = client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "stock-req-0002",
            "productId": "p-bread",
            "units": 1,
            "expiryDate": expiry.isoformat(),
            "date": date.today().isoformat(),
        },
    )
    assert response.status_code == 422

    boundary = client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "stock-req-0004",
            "productId": "p-bread",
            "units": 1,
            "expiryDate": (date.today() + timedelta(days=60)).isoformat(),
            "date": date.today().isoformat(),
        },
    )
    assert boundary.status_code == 200

    past = client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "stock-req-past",
            "productId": "p-bread",
            "units": 1,
            "expiryDate": (date.today() - timedelta(days=1)).isoformat(),
            "date": date.today().isoformat(),
        },
    )
    invalid = client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "stock-req-invalid",
            "productId": "p-bread",
            "units": 1,
            "expiryDate": "not-a-date",
            "date": date.today().isoformat(),
        },
    )
    assert past.status_code == invalid.status_code == 422


def test_cards_include_forecast_and_stock_context(client, auth_headers):
    card = create_card(client, auth_headers)
    assert {"forecast", "unitsOnHand", "daysToExpiry"} <= card.keys()
    assert card["id"].startswith("shop-1-")


def test_decisions_are_append_only_and_retry_safe(client, auth_headers):
    card = create_card(client, auth_headers)
    endpoint = "/decisions"
    first_payload = {
        "requestId": "decision-req-0001",
        "cardId": card["id"],
        "decision": "approve",
    }
    first = client.post(endpoint, headers=auth_headers, json=first_payload)
    retry = client.post(endpoint, headers=auth_headers, json=first_payload)
    second = client.post(
        endpoint,
        headers=auth_headers,
        json={
            "requestId": "decision-req-0002",
            "cardId": card["id"],
            "decision": "edit",
            "editedAction": "ORDER",
            "editedQuantity": 2,
        },
    )
    third = client.post(
        endpoint,
        headers=auth_headers,
        json={
            "requestId": "decision-req-0003",
            "cardId": card["id"],
            "decision": "reject",
        },
    )
    assert first.status_code == retry.status_code == second.status_code == third.status_code == 200
    assert first.json() == retry.json()
    assert first.json()["revision"] == 1
    assert second.json()["revision"] == 2
    assert third.json()["revision"] == 3
    history = client.get("/decisions", headers=auth_headers).json()
    assert [entry["revision"] for entry in history] == [1, 2, 3]
    assert history[0]["originalCard"] == history[0]["finalCard"]
    assert history[1]["finalCard"]["quantity"] == 2
    assert history[0]["actorEmail"] == "owner@example.com"


def test_outcome_score_uses_observations_and_is_preserved_in_snapshot(client, auth_headers):
    card = create_card(client, auth_headers)
    response = client.post(
        "/outcomes",
        headers=auth_headers,
        json={
            "requestId": "outcome-req-0001",
            "cardId": card["id"],
            "soldOut": True,
            "unitsSold": 3,
            "unitsWasted": card["expectedWasteIfNothing"] + 1,
        },
    )
    retry = client.post(
        "/outcomes",
        headers=auth_headers,
        json={
            "requestId": "outcome-req-0001",
            "cardId": card["id"],
            "soldOut": True,
            "unitsSold": 3,
            "unitsWasted": card["expectedWasteIfNothing"] + 1,
        },
    )
    assert response.status_code == retry.status_code == 200
    assert response.json() == retry.json()
    assert response.json()["rating"] == "mixed"
    assert response.json()["soldOut"] is True
    snapshot = client.get("/snapshot", headers=auth_headers).json()
    assert snapshot["outcomes"][0]["rating"] == "mixed"


def test_incomplete_outcome_is_saved_as_unscored(client, auth_headers):
    card = create_card(client, auth_headers)
    response = client.post(
        "/outcomes",
        headers=auth_headers,
        json={"requestId": "outcome-req-incomplete", "cardId": card["id"]},
    )
    assert response.status_code == 200
    assert response.json()["rating"] == "unscored"


def test_shop_data_isolation(client, auth_headers):
    card = create_card(client, auth_headers)
    other_headers = login(client, "other-test-google-id-token")
    assert client.get("/snapshot", headers=other_headers).json()["cards"] == []
    response = client.post(
        "/decisions",
        headers=other_headers,
        json={"requestId": "other-req-0001", "cardId": card["id"], "decision": "approve"},
    )
    assert response.status_code == 404


def test_local_kpi_job_is_idempotent(database, client, auth_headers, today):
    from app.analytics import build_daily_kpis, read_daily_kpi

    card = create_card(client, auth_headers)
    client.post(
        "/outcomes",
        headers=auth_headers,
        json={
            "requestId": "outcome-req-0002",
            "cardId": card["id"],
            "soldOut": False,
            "unitsSold": 4,
            "unitsWasted": 0,
        },
    )
    assert build_daily_kpis(database, today) == 1
    with database.connection() as connection:
        first = read_daily_kpi(connection, "shop-1", today)
    assert first["card_count"] == 1
    assert first["outcome_count"] == 1
    assert first["provenance"] == "local_observed"
    assert build_daily_kpis(database, today) == 1
    with database.connection() as connection:
        second = read_daily_kpi(connection, "shop-1", today)
    assert second["units_sold"] == 4
    assert second["units_wasted"] == 0


def test_local_kpi_job_includes_late_outcomes(database, client, auth_headers, today):
    from app.analytics import build_daily_kpis, read_daily_kpi

    card = create_card(client, auth_headers)
    assert build_daily_kpis(database, today) == 1
    with database.connection() as connection:
        before = read_daily_kpi(connection, "shop-1", today)
    assert before["outcome_count"] == 0

    response = client.post(
        "/outcomes",
        headers=auth_headers,
        json={
            "requestId": "outcome-late-0001",
            "cardId": card["id"],
            "soldOut": False,
            "unitsSold": 6,
            "unitsWasted": 1,
        },
    )
    assert response.status_code == 200
    assert build_daily_kpis(database, today) == 1
    with database.connection() as connection:
        after = read_daily_kpi(connection, "shop-1", today)
    assert after["outcome_count"] == 1
    assert after["units_sold"] == 6
    assert after["units_wasted"] == 1


def test_database_transaction_rolls_back_kpi_write(database, today):
    with pytest.raises(RuntimeError, match="force rollback"):
        with database.transaction() as connection:
            connection.execute(
                """
                INSERT INTO daily_kpis(
                    shop_id, metric_date, card_count, outcome_count, units_sold,
                    units_wasted, stockouts, right_count, provenance, updated_at
                ) VALUES (?, ?, 1, 0, 0, 0, 0, 0, 'local_observed', 'test')
                """,
                ("shop-1", today.isoformat()),
            )
            raise RuntimeError("force rollback")
    with database.connection() as connection:
        assert connection.execute("SELECT COUNT(*) FROM daily_kpis").fetchone()[0] == 0


def test_metrics_query_matches_existing_client_contract(client, auth_headers):
    today = date.today().isoformat()
    response = client.get(f"/metrics?from={today}&to={today}", headers=auth_headers)
    assert response.status_code == 200
    assert response.json()["from"] == today


# ---------------------------------------------------------------------------
# Firestore-mode forecast history consistency
# ---------------------------------------------------------------------------


def _make_firestore_client(tmp_path):
    """Return a TestClient wired to Firestore-mode with MemoryFirestore."""
    from fastapi.testclient import TestClient

    from app.auth import Identity
    from app.config import Settings
    from app.db import Database
    from app.firestore import FirestoreRepository, MemoryFirestore
    from app.identity import AllowlistEntry, FirestoreIdentityStore
    from app.main import create_app

    memory = MemoryFirestore()
    # Pre-populate the allowlist in memory.
    memory.put("allowlist/owner@example.com", {"email": "owner@example.com", "shopId": "shop-fs", "shopName": "FS Shop", "active": True})
    # Pre-populate shop document and products.
    memory.put("shops/shop-fs", {"shopId": "shop-fs", "isSynthetic": False})
    from app.db import PRODUCTS
    for product in PRODUCTS:
        memory.put(f"shops/shop-fs/products/{product['id']}", {
            "name": product["name"], "unit": product["unit"], "unitPlural": product["unitPlural"],
            "pack": product["pack"], "unitCost": product["unitCost"], "shelfLifeDays": product["shelfLifeDays"],
            "unitWeightKg": product["unitWeightKg"], "image": product["image"], "typicalDemand": product["typicalDemand"],
        })
    firestore_repo = FirestoreRepository("memory", "shelfsense-local", memory=memory)
    fs_identity = FirestoreIdentityStore(firestore_repo)

    settings = Settings(
        database_path=tmp_path / "fs_test.sqlite3",
        google_client_id="test-client",
        local_auth=True,
        session_days=30,
        data_backend="firestore",
        firestore_emulator_host="memory",
        google_cloud_project="shelfsense-local",
    )

    def verify(token: str, audience: str) -> Identity:
        if token == "fs-owner-test-google-id-token":
            return Identity(email="owner@example.com", email_verified=True)
        if token == "fs-new-user-test-google-id-token":
            return Identity(email="new@example.com", email_verified=True)
        raise ValueError("Invalid token")

    app = create_app(settings, google_verifier=verify, firestore=firestore_repo)
    app.state.identity = fs_identity
    return TestClient(app), memory


def test_firestore_google_signin_rejects_unallowlisted_email(tmp_path):
    client, memory = _make_firestore_client(tmp_path)
    token = "fs-new-user-test-google-id-token"

    response = client.post("/auth/google", json={"idToken": token, "shopName": "Fresh Foods"})
    assert response.status_code == 403
    assert "allowlist/new@example.com" not in memory.documents


def test_firestore_demo_shop_is_shared_and_has_synthetic_impact_history(tmp_path):
    client, memory = _make_firestore_client(tmp_path)
    existing_check = {
        "productId": "p-yoghurt",
        "units": 9,
        "date": (date.today() - timedelta(days=1)).isoformat(),
    }
    memory.put("shops/shop-demo/stockChecks/user-existing-check", existing_check)
    first = client.post("/auth/demo")
    assert first.status_code == 200
    saved_check = memory.get("shops/shop-demo/stockChecks/user-existing-check")
    assert {key: value for key, value in saved_check.items() if key != "id"} == existing_check
    first_headers = {"Authorization": f"Bearer {first.json()['token']}"}

    today = date.today()
    from_date = (today - timedelta(days=27)).isoformat()
    metrics = client.get(
        f"/metrics?from={from_date}&to={today.isoformat()}",
        headers=first_headers,
    )
    assert metrics.status_code == 200
    assert metrics.json()["provenance"] == "synthetic"
    assert len(metrics.json()["days"]) >= 20

    second = client.post("/auth/demo")
    assert second.status_code == 200
    assert second.json()["user"]["shopId"] == first.json()["user"]["shopId"]
    second_headers = {"Authorization": f"Bearer {second.json()['token']}"}
    card = client.get("/snapshot", headers=first_headers).json()["cards"][0]
    decision = client.post(
        "/decisions",
        headers=first_headers,
        json={"requestId": "fs-demo-shared-click-001", "cardId": card["id"], "decision": "approve"},
    )
    assert decision.status_code == 200
    second_snapshot = client.get("/snapshot", headers=second_headers).json()
    assert any(item["requestId"] == "fs-demo-shared-click-001" for item in second_snapshot["decisions"])
    assert f"shops/shop-demo/outcomes" in {path.rsplit("/", 1)[0] for path in memory.documents if "/outcomes/" in path}


def test_firestore_mode_cards_generate_forecast_history(tmp_path):
    """In Firestore mode, card generation must write forecastHistory documents."""
    client, memory = _make_firestore_client(tmp_path)

    # Sign in.
    login = client.post("/auth/google", json={"idToken": "fs-owner-test-google-id-token"})
    assert login.status_code == 200
    headers = {"Authorization": f"Bearer {login.json()['token']}"}

    today = date.today().isoformat()
    expiry = (date.today() + timedelta(days=3)).isoformat()

    # Post a stock check for one product.
    sc = client.post(
        "/stock-checks",
        headers=headers,
        json={
            "requestId": "fs-sc-001",
            "productId": "p-bread",
            "units": 5,
            "expiryDate": expiry,
            "date": today,
            "labelReadBy": "manual",
        },
    )
    assert sc.status_code == 200

    # Generate cards.
    cards_resp = client.post("/cards/generate", headers=headers, json={"date": today})
    assert cards_resp.status_code == 200
    cards = cards_resp.json()
    assert cards, "Expected at least one card"

    # Verify forecastHistory was written.
    fh_prefix = "shops/shop-fs/forecastHistory"
    history_docs = [doc for path, doc in memory.documents.items() if path.startswith(fh_prefix + "/")]
    assert history_docs, "forecastHistory must be written in Firestore mode"
    # Each history doc must contain the forecast and productId.
    for doc in history_docs:
        assert "forecast" in doc
        assert "productId" in doc
        assert "date" in doc


def test_firestore_mode_cards_contain_all_contract_fields(tmp_path):
    """Cards generated in Firestore mode must expose all API contract fields."""
    client, memory = _make_firestore_client(tmp_path)
    login = client.post("/auth/google", json={"idToken": "fs-owner-test-google-id-token"})
    headers = {"Authorization": f"Bearer {login.json()['token']}"}
    today = date.today().isoformat()
    expiry = (date.today() + timedelta(days=3)).isoformat()
    client.post("/stock-checks", headers=headers, json={"requestId": "fs-sc-002", "productId": "p-milk", "units": 8, "expiryDate": expiry, "date": today, "labelReadBy": "manual"})
    cards = client.post("/cards/generate", headers=headers, json={"date": today}).json()
    assert cards
    for card in cards:
        assert {"id", "productId", "date", "action", "confidence", "forecast", "unitsOnHand", "daysToExpiry", "expectedWasteIfNothing"} <= card.keys()


# ---------------------------------------------------------------------------
# Pub/Sub consumer integration (in-process MemoryTransport)
# ---------------------------------------------------------------------------


def test_pubsub_consumer_delivers_to_handler_and_acks(tmp_path):
    """PubSubConsumer.consume() must call the handler for each message."""
    from app.pubsub import PubSubConsumer

    consumer = PubSubConsumer(host="", project="shelfsense-local")
    received: list[dict] = []

    # Publish a few events directly into the in-memory transport.
    consumer.publish("stock-checks", {"type": "stock_check.saved", "shopId": "s1", "date": "2026-11-15"})
    consumer.publish("stock-checks", {"type": "stock_check.saved", "shopId": "s1", "date": "2026-11-16"})

    result = consumer.consume("stock-checks", lambda payload: received.append(payload))
    assert result["processed"] == 2
    assert result["failed"] == 0
    assert len(received) == 2
    # Queue must be drained — a second consume call returns nothing.
    result2 = consumer.consume("stock-checks", lambda payload: received.append(payload))
    assert result2["processed"] == 0


def test_pubsub_consumer_dead_letters_after_max_attempts(tmp_path):
    """Failed handlers must be dead-lettered after MAX_ATTEMPTS retries."""
    from app.pubsub import MAX_ATTEMPTS, PubSubConsumer

    consumer = PubSubConsumer(host="", project="shelfsense-local")
    consumer.publish("outcomes", {"type": "outcome.saved", "rating": "right"})

    def always_fail(payload):
        raise RuntimeError("simulated handler failure")

    # Drive until dead-lettered.
    for _ in range(MAX_ATTEMPTS):
        result = consumer.consume("outcomes", always_fail)

    # After MAX_ATTEMPTS the message must be dead-lettered and cleared.
    final = consumer.consume("outcomes", always_fail)
    assert final["processed"] == 0
    # DLQ should contain the dead-lettered message.
    dlq_messages = consumer._memory.get("outcomes-dlq", [])
    assert dlq_messages, "Dead-lettered message must appear in the DLQ"


# ---------------------------------------------------------------------------
# Label upload / retrieve / delete
# ---------------------------------------------------------------------------


from unittest.mock import MagicMock, patch

from app.storage import LabelStorage


def _jpeg_bytes() -> bytes:
    """Minimal valid JPEG magic bytes for validation testing."""
    return b"\xff\xd8\xff\xe0" + b"\x00" * 16


def test_cloud_storage_uses_runtime_credentials():
    class Credentials:
        def before_request(self, request, method, url, headers):
            headers["Authorization"] = "Bearer runtime-token"

    responses = []
    for _ in range(3):
        response = MagicMock()
        response.__enter__.return_value = response
        response.read.return_value = _jpeg_bytes()
        response.headers.get.return_value = "image/jpeg"
        responses.append(response)

    with patch("app.storage.urllib.request.urlopen", side_effect=responses) as urlopen:
        storage = LabelStorage(
            bucket="shelfsense-labels",
            backend="gcs",
            credentials=Credentials(),
        )
        uploaded = storage.upload("shop-1/label.jpg", _jpeg_bytes(), "image/jpeg")
        downloaded = storage.get("shop-1/label.jpg")
        assert storage.delete("shop-1/label.jpg")

    assert uploaded.size == len(_jpeg_bytes())
    assert downloaded is not None and downloaded.data == _jpeg_bytes()
    assert all(
        call.args[0].get_header("Authorization") == "Bearer runtime-token"
        for call in urlopen.call_args_list
    )


def test_label_routes_are_disabled(client, auth_headers):
    assert client.post("/labels", headers=auth_headers, json={}).status_code == 404
    assert client.get("/labels/shop-1/test-label.jpg", headers=auth_headers).status_code == 404
    assert client.delete("/labels/shop-1/test-label.jpg", headers=auth_headers).status_code == 404
    assert client.post("/labels/read", headers=auth_headers, json={}).status_code == 404


# ---------------------------------------------------------------------------
# Session revocation endpoint
# ---------------------------------------------------------------------------


def test_revoke_sessions_endpoint(client, auth_headers):
    """POST /auth/sessions/revoke must remove all sessions for the signed-in user."""
    response = client.post("/auth/sessions/revoke", headers=auth_headers, json={})
    assert response.status_code == 200
    assert isinstance(response.json()["revoked"], int)
    # Token should now be invalid.
    assert client.get("/products", headers=auth_headers).status_code == 401


def test_revoke_sessions_forbidden_for_other_shop(client, auth_headers):
    """A user must not be able to revoke another shop's sessions."""
    response = client.post("/auth/sessions/revoke", headers=auth_headers, json={"email": "other@example.com"})
    assert response.status_code == 403

