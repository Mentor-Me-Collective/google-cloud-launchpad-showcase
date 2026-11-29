"""
Offline outbox behaviour tests.

Covers:
- Idempotent replay of stock-checks, decisions, and outcomes (same requestId
  returns the same response without mutation).
- Optimistic-lock conflict detection: a second device updating a stock check
  while the first is offline triggers HTTP 409 with conflict metadata.
- Multiple offline days: stock checks for different dates are all accepted.
"""
from __future__ import annotations

from datetime import date, timedelta


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------


def _make_stock_check(
    client,
    headers,
    request_id: str,
    units: int,
    product_id: str = "p-bread",
    check_date: str | None = None,
    expiry_offset: int = 3,
    base_checked_at: str | None = None,
):
    today = date.today()
    return client.post(
        "/stock-checks",
        headers=headers,
        json={
            "requestId": request_id,
            "productId": product_id,
            "units": units,
            "expiryDate": (today + timedelta(days=expiry_offset)).isoformat(),
            "date": check_date or today.isoformat(),
            "labelReadBy": "manual",
            **({"baseCheckedAt": base_checked_at} if base_checked_at else {}),
        },
    )


# ---------------------------------------------------------------------------
# Stock-check idempotency
# ---------------------------------------------------------------------------


def test_stock_check_replay_returns_identical_response(client, auth_headers):
    """Submitting the same requestId twice must return the identical response."""
    first = _make_stock_check(client, auth_headers, "off-req-001", units=5)
    assert first.status_code == 200
    replay = _make_stock_check(client, auth_headers, "off-req-001", units=5)
    assert replay.status_code == 200
    assert first.json() == replay.json()


def test_stock_check_replay_does_not_overwrite_newer_values(client, auth_headers):
    """A replayed stock-check must not overwrite a more-recent write."""
    first = _make_stock_check(client, auth_headers, "off-req-002", units=3)
    assert first.status_code == 200
    # Second device writes a newer value with its own requestId.
    newer = _make_stock_check(client, auth_headers, "off-req-003", units=10)
    assert newer.status_code == 200
    # Replaying the first requestId should still return the original response.
    replay = _make_stock_check(client, auth_headers, "off-req-002", units=3)
    assert replay.status_code == 200
    assert replay.json()["units"] == 3
    # Latest value in the snapshot is from the second device.
    snapshot = client.get("/snapshot", headers=auth_headers).json()
    latest = snapshot["stockChecks"][0]
    assert latest["units"] == 10


def test_stock_check_conflict_detected_via_base_checked_at(client, auth_headers):
    """
    If device A was offline and based its check on an older state, but the server
    already has a stock check with a different checkedAt timestamp,
    device A's queued write must receive HTTP 409.
    """
    first = _make_stock_check(client, auth_headers, "off-req-010", units=4)
    assert first.status_code == 200

    # Device A's queued write arrives with a stale baseCheckedAt timestamp.
    stale_base_checked_at = "2026-11-01T08:00:00+00:00"
    conflict = _make_stock_check(
        client,
        auth_headers,
        "off-req-012",
        units=5,
        base_checked_at=stale_base_checked_at,
    )
    assert conflict.status_code == 409
    body = conflict.json()
    assert body["detail"]["conflict"] is True
    assert "current" in body["detail"]


# ---------------------------------------------------------------------------
# Decision idempotency
# ---------------------------------------------------------------------------


def _create_card(client, headers):
    today = date.today().isoformat()
    _make_stock_check(client, headers, "off-card-sc-001", units=2)
    cards = client.post("/cards/generate", headers=headers, json={"date": today})
    assert cards.status_code == 200
    return cards.json()[0]


def test_decision_replay_returns_identical_response(client, auth_headers):
    card = _create_card(client, auth_headers)
    payload = {
        "requestId": "off-dec-001",
        "cardId": card["id"],
        "decision": "approve",
    }
    first = client.post("/decisions", headers=auth_headers, json=payload)
    assert first.status_code == 200
    replay = client.post("/decisions", headers=auth_headers, json=payload)
    assert replay.status_code == 200
    assert first.json() == replay.json()


def test_decision_revisions_increment_across_offline_queue(client, auth_headers):
    """Multiple offline decisions for the same card must have incrementing revisions."""
    card = _create_card(client, auth_headers)
    r1 = client.post(
        "/decisions",
        headers=auth_headers,
        json={"requestId": "off-dec-010", "cardId": card["id"], "decision": "approve"},
    )
    r2 = client.post(
        "/decisions",
        headers=auth_headers,
        json={
            "requestId": "off-dec-011",
            "cardId": card["id"],
            "decision": "edit",
            "editedAction": "ORDER",
            "editedQuantity": 3,
        },
    )
    r3 = client.post(
        "/decisions",
        headers=auth_headers,
        json={"requestId": "off-dec-012", "cardId": card["id"], "decision": "reject"},
    )
    assert r1.status_code == r2.status_code == r3.status_code == 200
    assert r1.json()["revision"] == 1
    assert r2.json()["revision"] == 2
    assert r3.json()["revision"] == 3


# ---------------------------------------------------------------------------
# Outcome idempotency
# ---------------------------------------------------------------------------


def test_outcome_replay_returns_identical_response(client, auth_headers):
    card = _create_card(client, auth_headers)
    payload = {
        "requestId": "off-out-001",
        "cardId": card["id"],
        "soldOut": False,
        "unitsSold": 2,
        "unitsWasted": 0,
    }
    first = client.post("/outcomes", headers=auth_headers, json=payload)
    assert first.status_code == 200
    replay = client.post("/outcomes", headers=auth_headers, json=payload)
    assert replay.status_code == 200
    assert first.json() == replay.json()


# ---------------------------------------------------------------------------
# Multi-day offline queue
# ---------------------------------------------------------------------------


def test_stock_checks_across_multiple_offline_days_are_all_accepted(client, auth_headers):
    """Stock checks for different dates must all be stored independently."""
    today = date.today()
    for offset in range(3):
        check_date = (today - timedelta(days=offset)).isoformat()
        response = _make_stock_check(
            client,
            auth_headers,
            f"off-multiday-{offset}",
            units=offset + 1,
            check_date=check_date,
        )
        assert response.status_code == 200, f"Failed for offset {offset}: {response.text}"
