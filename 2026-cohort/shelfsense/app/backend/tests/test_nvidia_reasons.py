"""Automated tests for F6 NVIDIA card reasons, guardrails, and F11 usage caps."""
from __future__ import annotations

import json
import time
from datetime import date, timedelta
from dataclasses import replace

import httpx
import pytest

from app.nvidia import (
    enrich_cards_with_reasons,
    user_hash_for_email,
    validate_card_reason,
)


def _sample_order_card() -> dict:
    return {
        "id": "shop-1-2026-11-23-p-milk",
        "productId": "p-milk",
        "date": "2026-11-23",
        "action": "ORDER",
        "quantity": 16,
        "discountPct": None,
        "reason": "Forecast demand is 20.0 units over the next two days; order 16 with a 10% buffer.",
        "reasonSource": "template",
        "confidence": "High",
        "expectedWasteIfNothing": 0,
        "forecast": 10.0,
        "unitsOnHand": 4,
        "daysToExpiry": 5,
    }


def test_user_hash_is_16_char_sha256_and_hides_email():
    digest = user_hash_for_email("Owner@Example.com ")
    assert len(digest) == 16
    assert digest == user_hash_for_email("owner@example.com")
    assert "owner" not in digest
    assert "@" not in digest


def test_validate_card_reason_accepts_grounded_plain_english():
    card = _sample_order_card()
    ok, code = validate_card_reason(
        "Fresh milk has 4 cartons on hand with forecast demand of 10 cartons. Order 16 cartons while expiry is 5 days away.",
        card=card,
        product_name="Fresh milk",
        unit_singular="carton",
        unit_plural="cartons",
    )
    assert ok is True
    assert code == "ok"


def test_validate_card_reason_rejects_invented_numbers_and_buffer_pct():
    card = _sample_order_card()
    # 10% mentions 10 (which happens to equal forecast=10), so test an ungrounded 15% buffer or 99 units:
    ok_num, code_num = validate_card_reason(
        "Fresh milk has 4 cartons on hand, so order 99 cartons today.",
        card=card,
        product_name="Fresh milk",
        unit_singular="carton",
        unit_plural="cartons",
    )
    assert ok_num is False
    assert code_num.startswith("invented_number")

    # Also test spelled-out number word not on the card ("twelve" = 12):
    ok_word, code_word = validate_card_reason(
        "You only have 4 cartons of Fresh milk left, so order twelve cartons.",
        card=card,
        product_name="Fresh milk",
        unit_singular="carton",
        unit_plural="cartons",
    )
    assert ok_word is False
    assert code_word == "invented_number_word:twelve"


def test_validate_card_reason_rejects_invented_product():
    card = _sample_order_card()
    ok, code = validate_card_reason(
        "You have 4 cartons of Fresh milk and bread on hand, so order 16 cartons.",
        card=card,
        product_name="Fresh milk",
        unit_singular="carton",
        unit_plural="cartons",
    )
    assert ok is False
    assert code == "invented_product:bread"


def test_validate_card_reason_rejects_over_40_words_or_over_2_sentences():
    card = _sample_order_card()
    three_sentences = (
        "Fresh milk has 4 cartons on hand. Forecast is 10 cartons. Order 16 cartons now."
    )
    ok_s, code_s = validate_card_reason(
        three_sentences, card, "Fresh milk", "carton", "cartons"
    )
    assert ok_s is False
    assert code_s == "sentence_count_out_of_bounds"

    long_text = (
        "Because your Fresh milk currently shows exactly 4 cartons sitting on the shelf "
        "and our daily shop demand forecast predicts 10 cartons with 5 days remaining "
        "before the earliest expiry date arrives on the shelf, please go ahead and order "
        "16 cartons right away today."
    )
    assert len(long_text.split()) > 40
    ok_w, code_w = validate_card_reason(
        long_text, card, "Fresh milk", "carton", "cartons"
    )
    assert ok_w is False
    assert code_w == "word_count_out_of_bounds"


def test_api_cards_generate_uses_nvidia_when_valid_and_strips_pii(client, auth_headers, database):
    captured_payloads: list[dict] = []

    def fake_post(url: str, *, headers: dict, json: dict, timeout: float) -> httpx.Response:
        captured_payloads.append(json)
        return httpx.Response(
            200,
            json={
                "choices": [
                    {
                        "message": {
                            "content": "Agege bread has 3 loaves on hand with forecast 18 loaves and 2 days to expiry. Order 37 loaves today."
                        }
                    }
                ]
            },
        )

    client.app.state.settings = replace(
        client.app.state.settings,
        nvidia_api_key="nvapi-test-key-not-real",
    )
    client.app.state.nvidia_http_post = fake_post

    today = date.today()
    sc = client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "nv-sc-0001",
            "productId": "p-bread",
            "units": 3,
            "expiryDate": (today + timedelta(days=4)).isoformat(),
            "date": today.isoformat(),
            "labelReadBy": "manual",
        },
    )
    assert sc.status_code == 200

    # First check what quantity domain.py produces for p-bread (units=3, expiry=+4d) so fake_post matches it
    def adaptive_post(url: str, *, headers: dict, json: dict, timeout: float) -> httpx.Response:
        captured_payloads.append(json)
        user_msg = json["messages"][1]["content"]
        # Verify zero PII leaked into prompt
        assert "owner@example.com" not in user_msg
        assert "shop-1" not in user_msg
        data = __import__("json").loads(user_msg.split("\n", 1)[1])
        qty = data.get("order_quantity", 0)
        on_hand = data["on_hand"]
        fc = data["forecast_demand"]
        return httpx.Response(
            200,
            json={
                "choices": [
                    {
                        "message": {
                            "content": f"{data['product']} has {on_hand} {data['unit']} on hand vs forecast {fc}. Order {qty} {data['unit']} today."
                        }
                    }
                ]
            },
        )

    client.app.state.nvidia_http_post = adaptive_post
    resp = client.post("/cards/generate", headers=auth_headers, json={"date": today.isoformat()})
    assert resp.status_code == 200
    card = resp.json()[0]
    assert card["reasonSource"] == "nvidia"
    assert "Agege bread has 3 loaves on hand" in card["reason"]
    assert len(captured_payloads) == 1

    # Verify raw email is never stored in nvidia_usage or ai_audit_log
    with database.connection() as conn:
        usage_rows = conn.execute("SELECT user_hash, nvidia_calls FROM nvidia_usage").fetchall()
        audit_rows = conn.execute("SELECT user_hash, event, details_json FROM ai_audit_log").fetchall()
        stored_card = conn.execute(
            "SELECT reason, reason_source FROM cards WHERE shop_id = 'shop-1' AND product_id = 'p-bread' AND card_date = ?",
            (today.isoformat(),),
        ).fetchone()
    assert any(r["nvidia_calls"] == 1 and "@" not in r["user_hash"] for r in usage_rows)
    assert any(r["event"] == "card_shown" for r in audit_rows)
    assert all("owner@example.com" not in r["details_json"] for r in audit_rows)
    assert stored_card["reason"] == card["reason"]
    assert stored_card["reason_source"] == "nvidia"


def test_timeout_and_429_and_hallucination_fallback_to_template(client, auth_headers, database):
    today = date.today()
    client.post(
        "/stock-checks",
        headers=auth_headers,
        json={
            "requestId": "nv-sc-timeout",
            "productId": "p-milk",
            "units": 4,
            "expiryDate": (today + timedelta(days=5)).isoformat(),
            "date": today.isoformat(),
            "labelReadBy": "manual",
        },
    )
    client.app.state.settings = replace(
        client.app.state.settings,
        nvidia_api_key="nvapi-test-key-not-real",
    )

    # 1. Simulate timeout (> 8s)
    def timeout_post(url: str, **kwargs) -> httpx.Response:
        raise httpx.ReadTimeout("NVIDIA timed out after 8s")

    client.app.state.nvidia_http_post = timeout_post
    r1 = client.post("/cards/generate", headers=auth_headers, json={"date": today.isoformat()})
    assert r1.status_code == 200
    assert r1.json()[0]["reasonSource"] == "template"
    assert "buffer" in r1.json()[0]["reason"]

    # 2. Simulate HTTP 429 rate limit
    client.app.state.nvidia_http_post = lambda url, **kw: httpx.Response(429, json={"detail": "Too Many Requests"})
    r2 = client.post("/cards/generate", headers=auth_headers, json={"date": today.isoformat()})
    assert r2.status_code == 200
    assert r2.json()[0]["reasonSource"] == "template"

    # 3. Simulate hallucinated number (999)
    client.app.state.nvidia_http_post = lambda url, **kw: httpx.Response(
        200,
        json={"choices": [{"message": {"content": "Fresh milk has 999 cartons on hand so hold."}}]},
    )
    r3 = client.post("/cards/generate", headers=auth_headers, json={"date": today.isoformat()})
    assert r3.status_code == 200
    assert r3.json()[0]["reasonSource"] == "template"

    with database.connection() as conn:
        errors = [
            json.loads(row["details_json"])["errorType"]
            for row in conn.execute("SELECT details_json FROM ai_audit_log WHERE event = 'nvidia_error'").fetchall()
        ]
    assert "timeout" in errors
    assert "http_429_rate_limit" in errors
    assert any(err.startswith("guardrail_invented_number") for err in errors)


def test_daily_user_cap_enforced_and_logs_usage_cap_hit(client, auth_headers, database):
    today = date.today()
    for idx, pid in enumerate(("p-bread", "p-milk", "p-eggs")):
        client.post(
            "/stock-checks",
            headers=auth_headers,
            json={
                "requestId": f"cap-sc-{idx}",
                "productId": pid,
                "units": 2,
                "expiryDate": (today + timedelta(days=5)).isoformat(),
                "date": today.isoformat(),
                "labelReadBy": "manual",
            },
        )

    # Set daily user cap to 2 calls, then generate 3 cards -> 2 NVIDIA + 1 template fallback!
    client.app.state.settings = replace(
        client.app.state.settings,
        nvidia_api_key="nvapi-test-key-not-real",
        nvidia_daily_user_cap=2,
    )

    def ok_post(url: str, *, headers: dict, json: dict, timeout: float) -> httpx.Response:
        data = __import__("json").loads(json["messages"][1]["content"].split("\n", 1)[1])
        qty = data.get("order_quantity")
        on_hand = data["on_hand"]
        if qty is not None:
            msg = f"{data['product']} has {on_hand} {data['unit']} left. Order {qty} {data['unit']}."
        else:
            msg = f"{data['product']} has {on_hand} {data['unit']} covering forecast {data['forecast_demand']}."
        return httpx.Response(200, json={"choices": [{"message": {"content": msg}}]})

    client.app.state.nvidia_http_post = ok_post
    resp = client.post("/cards/generate", headers=auth_headers, json={"date": today.isoformat()})
    assert resp.status_code == 200
    sources = [c["reasonSource"] for c in resp.json()]
    assert sources.count("nvidia") == 2
    assert sources.count("template") == 1

    with database.connection() as conn:
        cap_events = conn.execute(
            "SELECT COUNT(*) FROM ai_audit_log WHERE event = 'usage_cap_hit'"
        ).fetchone()[0]
    assert cap_events == 1


def test_five_cards_execute_in_parallel_under_speed_budget(database):
    from app.config import Settings
    from app.db import PRODUCTS

    cards = [
        {
            "id": f"c-{i}",
            "productId": p["id"],
            "date": "2026-11-23",
            "action": "HOLD",
            "quantity": None,
            "discountPct": None,
            "reason": f"{p['typicalDemand']} units cover forecast demand.",
            "confidence": "High",
            "expectedWasteIfNothing": 0,
            "forecast": float(p["typicalDemand"]),
            "unitsOnHand": int(p["typicalDemand"]) + 5,
            "daysToExpiry": 4,
        }
        for i, p in enumerate(PRODUCTS)
    ]
    products_by_id = {p["id"]: p for p in PRODUCTS}
    settings = Settings(
        database_path=database.path,
        google_client_id="test",
        nvidia_api_key="nvapi-test-parallel",
    )

    def slow_post(url: str, *, headers: dict, json: dict, timeout: float) -> httpx.Response:
        time.sleep(0.20)  # Sequential would take >= 1.0s; 5-way parallel takes ~0.22s
        data = __import__("json").loads(json["messages"][1]["content"].split("\n", 1)[1])
        msg = f"{data['product']} has {data['on_hand']} {data['unit']} on hand with {data['days_to_expiry']} days to expiry."
        return httpx.Response(200, json={"choices": [{"message": {"content": msg}}]})

    start = time.perf_counter()
    enriched = enrich_cards_with_reasons(
        cards=cards,
        products_by_id=products_by_id,
        user_email="parallel@example.com",
        shop_id="shop-1",
        card_date=date(2026, 11, 23),
        settings=settings,
        database=database,
        http_post=slow_post,
    )
    elapsed = time.perf_counter() - start
    assert all(c["reasonSource"] == "nvidia" for c in enriched)
    assert elapsed < 0.75, f"Expected parallel execution (<0.75s), took {elapsed:.2f}s"


def test_demo_session_cap_20_and_global_daily_cap_300(database):
    from app.config import Settings
    from app.db import PRODUCTS

    settings_defaults = Settings(database_path=database.path, google_client_id="test")
    assert settings_defaults.nvidia_daily_user_cap == 100
    assert settings_defaults.nvidia_demo_session_cap == 20
    assert settings_defaults.nvidia_daily_global_cap == 300

    products_by_id = {p["id"]: p for p in PRODUCTS}

    def _make_batch() -> list[dict]:
        return [
            {
                "id": f"c-{i}",
                "productId": p["id"],
                "date": "2026-11-23",
                "action": "HOLD",
                "quantity": None,
                "discountPct": None,
                "reason": f"{p['typicalDemand']} units cover forecast demand.",
                "confidence": "High",
                "expectedWasteIfNothing": 0,
                "forecast": float(p["typicalDemand"]),
                "unitsOnHand": int(p["typicalDemand"]) + 5,
                "daysToExpiry": 4,
            }
            for i, p in enumerate(PRODUCTS)
        ]

    def fast_post(url: str, *, headers: dict, json: dict, timeout: float) -> httpx.Response:
        data = __import__("json").loads(json["messages"][1]["content"].split("\n", 1)[1])
        msg = f"{data['product']} has {data['on_hand']} {data['unit']} on hand with {data['days_to_expiry']} days to expiry."
        return httpx.Response(200, json={"choices": [{"message": {"content": msg}}]})

    settings = Settings(
        database_path=database.path,
        google_client_id="test",
        nvidia_api_key="nvapi-test-caps",
        nvidia_demo_session_cap=20,
        nvidia_daily_global_cap=22,
    )

    # Demo session A: 4 batches x 5 cards = 20 NVIDIA calls allowed; 5th batch hits 20-session cap -> all template!
    for _ in range(4):
        res = enrich_cards_with_reasons(
            cards=_make_batch(),
            products_by_id=products_by_id,
            user_email="demo@shelfsense.app",
            shop_id="shop-demo",
            card_date=date(2026, 11, 23),
            settings=settings,
            database=database,
            http_post=fast_post,
            session_id="sess-aaa111",
        )
        assert [c["reasonSource"] for c in res].count("nvidia") == 5

    fifth = enrich_cards_with_reasons(
        cards=_make_batch(),
        products_by_id=products_by_id,
        user_email="demo@shelfsense.app",
        shop_id="shop-demo",
        card_date=date(2026, 11, 23),
        settings=settings,
        database=database,
        http_post=fast_post,
        session_id="sess-aaa111",
    )
    assert [c["reasonSource"] for c in fifth].count("nvidia") == 0

    # Demo session B gets its own fresh session quota, but hits the remaining global daily cap (22 - 20 = 2)!
    other_demo = enrich_cards_with_reasons(
        cards=_make_batch(),
        products_by_id=products_by_id,
        user_email="demo@shelfsense.app",
        shop_id="shop-demo",
        card_date=date(2026, 11, 23),
        settings=settings,
        database=database,
        http_post=fast_post,
        session_id="sess-bbb222",
    )
    assert [c["reasonSource"] for c in other_demo].count("nvidia") == 2
    assert [c["reasonSource"] for c in other_demo].count("template") == 3
