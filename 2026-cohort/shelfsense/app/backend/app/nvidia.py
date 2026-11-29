"""NVIDIA NIM integration for F6 plain-language card reasons and F11 usage caps.

Design guarantees (PRD AI Requirements & F6 / F11):
1. AI never decides quantities or actions — all card numbers come from domain.py.
2. Zero PII is sent to NVIDIA — only product name, unit, action, and card numbers.
3. Strict output guardrails before display:
   - 1 to 2 sentences, <= 40 words, plain English.
   - Zero invented products or numbers (every number must match the card).
4. Parallel execution across all cards (ThreadPoolExecutor) with an 8s timeout
   so 5 product cards complete well within the 10s total latency requirement.
5. Per-user (<= 100/day) and global daily call caps stored using a 16-char SHA-256
   email hash (never raw email), with automatic template fallback.
"""
from __future__ import annotations

import hashlib
import json
import logging
import math
import re
import ssl
import time
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from datetime import date
from typing import Any, Callable, Mapping
from urllib.parse import urlparse

import certifi
import httpx

from .config import Settings
from .db import Database, iso_now
from .firestore import FirestoreRepository

SYSTEM_PROMPT = (
    "You write short plain-English shelf advice for a small corner-shop owner. "
    "Write 1 or 2 short sentences (maximum 35 words total) explaining why this action "
    "is recommended. "
    "STRICT RULES:\n"
    "1. Mention the exact product name and repeat ONLY the exact numbers given in the JSON input.\n"
    "2. NEVER subtract, add, round, or calculate differences/gaps/percentages — do NOT write any "
    "digit or number word (like 'one', 'two', 'ten') unless that exact number is in the JSON input.\n"
    "3. NEVER mention any other grocery product.\n"
    "4. Output plain text only — no bullet points, no markdown, no quotes."
)

# Common grocery terms checked to ensure the LLM never hallucinates an unrelated item.
GROCERY_LEXICON: frozenset[str] = frozenset(
    {
        "bread",
        "agege",
        "loaf",
        "loaves",
        "tomato",
        "tomatoes",
        "milk",
        "yoghurt",
        "yogurt",
        "egg",
        "eggs",
        "spinach",
        "cheese",
        "butter",
        "chicken",
        "fish",
        "meat",
        "beef",
        "rice",
        "beans",
        "apple",
        "apples",
        "banana",
        "bananas",
        "orange",
        "oranges",
        "juice",
    }
)

NUMBER_WORDS: dict[str, float] = {
    "zero": 0.0,
    "one": 1.0,
    "two": 2.0,
    "three": 3.0,
    "four": 4.0,
    "five": 5.0,
    "six": 6.0,
    "seven": 7.0,
    "eight": 8.0,
    "nine": 9.0,
    "ten": 10.0,
    "eleven": 11.0,
    "twelve": 12.0,
    "thirteen": 13.0,
    "fourteen": 14.0,
    "fifteen": 15.0,
    "sixteen": 16.0,
    "seventeen": 17.0,
    "eighteen": 18.0,
    "nineteen": 19.0,
    "twenty": 20.0,
    "thirty": 30.0,
    "forty": 40.0,
    "fifty": 50.0,
    "sixty": 60.0,
    "seventy": 70.0,
    "eighty": 80.0,
    "ninety": 90.0,
    "hundred": 100.0,
    "thousand": 1000.0,
}

_DIGIT_RE = re.compile(r"(?<![A-Za-z])\d+(?:\.\d+)?(?![A-Za-z])")
_WORD_TOKEN_RE = re.compile(r"[A-Za-z]+(?:'[A-Za-z]+)?")


def _build_ssl_context() -> ssl.SSLContext:
    ctx = ssl.create_default_context()
    try:
        ctx.load_verify_locations(cafile=certifi.where())
    except OSError:
        pass
    return ctx


_SSL_CONTEXT = _build_ssl_context()


@dataclass(frozen=True)
class ReasonResult:
    reason: str
    reason_source: LiteralSource
    latency_ms: int
    error_type: str | None = None


LiteralSource = str  # "nvidia" | "template"


def user_hash_for_email(email: str) -> str:
    """Return the first 16 hex chars of SHA-256(lowercase email), per PRD privacy rules."""
    normalized = email.strip().lower()
    return hashlib.sha256(normalized.encode("utf-8")).hexdigest()[:16]


def _validate_https_endpoint(base_url: str) -> str:
    parsed = urlparse(base_url.strip())
    if parsed.scheme != "https" or not parsed.netloc:
        raise ValueError("NVIDIA_BASE_URL must be a valid https:// URL.")
    return base_url.strip().rstrip("/")


def allowed_card_numbers(card: Mapping[str, Any]) -> set[float]:
    """Return every numeric value displayed on the card that an explanation may cite."""
    allowed: set[float] = set()

    on_hand = card.get("unitsOnHand")
    if on_hand is not None:
        allowed.add(float(int(on_hand)))

    days_left = card.get("daysToExpiry")
    if days_left is not None:
        allowed.add(float(int(days_left)))

    forecast = card.get("forecast")
    if forecast is not None:
        fc_val = float(forecast)
        allowed.add(round(fc_val, 2))
        allowed.add(round(fc_val, 1))
        allowed.add(float(round(fc_val)))
        allowed.add(float(math.floor(fc_val)))
        allowed.add(float(math.ceil(fc_val)))

    expected_waste = card.get("expectedWasteIfNothing")
    if expected_waste is not None:
        allowed.add(float(int(expected_waste)))

    if card.get("action") == "ORDER" and card.get("quantity") is not None:
        allowed.add(float(int(card["quantity"])))

    if card.get("action") == "DISCOUNT" and card.get("discountPct") is not None:
        allowed.add(float(int(card["discountPct"])))

    return allowed


def _matches_any(value: float, allowed: set[float]) -> bool:
    return any(math.isclose(value, candidate, abs_tol=1e-4) for candidate in allowed)


def _split_sentences(text: str) -> list[str]:
    # Protect decimal numbers like 14.5 before splitting on sentence punctuation.
    protected = re.sub(r"(\d)\.(\d)", r"\1<DOT>\2", text.strip())
    parts = [part.strip() for part in re.split(r"[.!?]+", protected) if part.strip()]
    return [part.replace("<DOT>", ".") for part in parts]


def validate_card_reason(
    text: str,
    card: Mapping[str, Any],
    product_name: str,
    unit_singular: str = "unit",
    unit_plural: str = "units",
) -> tuple[bool, str]:
    """Verify LLM card reason obeys format, length, product, and strict number guardrails."""
    if not text or not text.strip():
        return False, "empty_output"

    cleaned = text.strip().strip('"').strip("'").strip()
    if "\n" in cleaned or cleaned.startswith(("-", "*", "{", "[", "```")):
        return False, "invalid_format"

    words = cleaned.split()
    if len(words) < 3 or len(words) > 40:
        return False, "word_count_out_of_bounds"

    sentences = _split_sentences(cleaned)
    if len(sentences) < 1 or len(sentences) > 2:
        return False, "sentence_count_out_of_bounds"

    # Guardrail 1: Never mention a grocery product not on this card.
    allowed_product_tokens = {
        tok.lower()
        for source in (product_name, unit_singular, unit_plural)
        for tok in _WORD_TOKEN_RE.findall(source or "")
    }
    # Handle yoghurt/yogurt spelling equivalence when yoghurt is the current product.
    if {"yoghurt", "yogurt"} & allowed_product_tokens:
        allowed_product_tokens |= {"yoghurt", "yogurt"}

    lower_tokens = [tok.lower() for tok in _WORD_TOKEN_RE.findall(cleaned)]
    for tok in lower_tokens:
        if tok in GROCERY_LEXICON and tok not in allowed_product_tokens:
            return False, f"invented_product:{tok}"

    # Guardrail 2: Every digit or number-word in the text must match the card's numbers.
    allowed_nums = allowed_card_numbers(card)
    cited_numbers: list[float] = []

    for match in _DIGIT_RE.findall(cleaned):
        num = float(match)
        cited_numbers.append(num)
        if not _matches_any(num, allowed_nums):
            return False, f"invented_number:{match}"

    for tok in lower_tokens:
        if tok in NUMBER_WORDS:
            num = NUMBER_WORDS[tok]
            cited_numbers.append(num)
            if not _matches_any(num, allowed_nums):
                return False, f"invented_number_word:{tok}"

    if not cited_numbers:
        return False, "no_card_numbers_cited"

    return True, "ok"


def build_card_prompt_payload(
    card: Mapping[str, Any],
    product_name: str,
    unit_plural: str = "units",
) -> dict[str, Any]:
    """Construct minimal, PII-free card payload sent to NVIDIA NIM."""
    forecast_raw = float(card.get("forecast", 0))
    forecast_display: int | float = (
        int(forecast_raw) if forecast_raw.is_integer() else round(forecast_raw, 1)
    )
    payload: dict[str, Any] = {
        "product": product_name,
        "unit": unit_plural,
        "recommended_action": str(card.get("action", "HOLD")),
        "forecast_demand": forecast_display,
        "on_hand": int(card.get("unitsOnHand", 0)),
        "days_to_expiry": int(card.get("daysToExpiry", 0)),
    }
    if card.get("action") == "ORDER" and card.get("quantity") is not None:
        payload["order_quantity"] = int(card["quantity"])
    if card.get("action") == "DISCOUNT" and card.get("discountPct") is not None:
        payload["discount_percent"] = int(card["discountPct"])
    expected_waste = card.get("expectedWasteIfNothing")
    if expected_waste is not None and int(expected_waste) > 0:
        payload["expected_waste_if_no_action"] = int(expected_waste)
    return payload


def log_ai_event(
    event: str,
    user_hash: str,
    shop_id: str,
    details: dict[str, Any],
    database: Database | None = None,
    firestore: FirestoreRepository | None = None,
) -> None:
    """Write privacy-safe AI telemetry/audit event (no raw email stored)."""
    timestamp = iso_now()
    if firestore is not None:
        safe_id = f"{timestamp.replace(':', '').replace('.', '')}_{event}_{user_hash[:8]}"
        try:
            firestore.put_document(
                f"auditLog/{safe_id}",
                {
                    "time": timestamp,
                    "userHash": user_hash,
                    "event": event,
                    "shopId": shop_id,
                    "details": details,
                },
            )
        except Exception as exc:
            logging.getLogger(__name__).warning("Firestore AI audit log skipped: %s", exc)
        return

    if database is not None:
        try:
            with database.transaction() as connection:
                connection.execute(
                    """
                    INSERT INTO ai_audit_log(logged_at, user_hash, event, shop_id, details_json)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    (timestamp, user_hash, event, shop_id, Database.json_dump(details)),
                )
        except Exception as exc:
            logging.getLogger(__name__).warning("SQLite AI audit log skipped: %s", exc)


def reserve_nvidia_calls(
    user_hash: str,
    shop_id: str,
    usage_date: date,
    requested: int,
    user_cap: int,
    global_cap: int,
    database: Database | None = None,
    firestore: FirestoreRepository | None = None,
    actor_scope_date: str | None = None,
) -> int:
    """Reserve up to `requested` NVIDIA calls within actor (owner/day or demo/session) and global daily caps."""
    if requested <= 0 or user_cap <= 0 or global_cap <= 0:
        if requested > 0:
            log_ai_event(
                "usage_cap_hit",
                user_hash,
                shop_id,
                {"date": usage_date.isoformat(), "cap": min(user_cap, global_cap)},
                database=database,
                firestore=firestore,
            )
        return 0

    date_str = usage_date.isoformat()
    actor_date_key = actor_scope_date or date_str
    global_key = "__global__"

    if firestore is not None:
        user_doc_path = f"usage/{actor_date_key}_{user_hash}"
        global_doc_path = f"usage/{date_str}_{global_key}"
        user_doc = firestore.get_document(user_doc_path) or {}
        global_doc = firestore.get_document(global_doc_path) or {}
        user_used = int(user_doc.get("nvidiaCalls", 0) or 0)
        global_used = int(global_doc.get("nvidiaCalls", 0) or 0)
        allowed = max(0, min(requested, user_cap - user_used, global_cap - global_used))
        if allowed > 0:
            now_str = iso_now()
            firestore.put_document(
                user_doc_path,
                {
                    "userHash": user_hash,
                    "date": actor_date_key,
                    "nvidiaCalls": user_used + allowed,
                    "updatedAt": now_str,
                },
            )
            firestore.put_document(
                global_doc_path,
                {
                    "userHash": global_key,
                    "date": date_str,
                    "nvidiaCalls": global_used + allowed,
                    "updatedAt": now_str,
                },
            )
        if allowed < requested:
            log_ai_event(
                "usage_cap_hit",
                user_hash,
                shop_id,
                {
                    "date": date_str,
                    "actorCalls": user_used + allowed,
                    "actorCap": user_cap,
                    "globalCalls": global_used + allowed,
                    "globalCap": global_cap,
                },
                firestore=firestore,
            )
        return allowed

    if database is not None:
        allowed = 0
        user_used = 0
        global_used = 0
        with database.transaction() as connection:
            u_row = connection.execute(
                "SELECT nvidia_calls FROM nvidia_usage WHERE user_hash = ? AND usage_date = ?",
                (user_hash, actor_date_key),
            ).fetchone()
            g_row = connection.execute(
                "SELECT nvidia_calls FROM nvidia_usage WHERE user_hash = ? AND usage_date = ?",
                (global_key, date_str),
            ).fetchone()
            user_used = int(u_row["nvidia_calls"]) if u_row else 0
            global_used = int(g_row["nvidia_calls"]) if g_row else 0
            allowed = max(0, min(requested, user_cap - user_used, global_cap - global_used))
            if allowed > 0:
                now_str = iso_now()
                for key, d_key, new_val in (
                    (user_hash, actor_date_key, user_used + allowed),
                    (global_key, date_str, global_used + allowed),
                ):
                    connection.execute(
                        """
                        INSERT INTO nvidia_usage(user_hash, usage_date, nvidia_calls, updated_at)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT(user_hash, usage_date) DO UPDATE SET
                            nvidia_calls = excluded.nvidia_calls,
                            updated_at = excluded.updated_at
                        """,
                        (key, d_key, new_val, now_str),
                    )
        if allowed < requested:
            log_ai_event(
                "usage_cap_hit",
                user_hash,
                shop_id,
                {
                    "date": date_str,
                    "actorCalls": user_used + allowed,
                    "actorCap": user_cap,
                    "globalCalls": global_used + allowed,
                    "globalCap": global_cap,
                },
                database=database,
            )
        return allowed

    return requested


def request_nvidia_card_reason(
    card: Mapping[str, Any],
    product_name: str,
    unit_singular: str,
    unit_plural: str,
    settings: Settings,
    http_post: Callable[..., httpx.Response] | None = None,
    model_override: str | None = None,
) -> ReasonResult:
    """Call NVIDIA NIM for one card and validate output; fall back to template on any fault."""
    fallback_text = str(card.get("reason", "")).strip()
    api_key = settings.nvidia_api_key.strip()
    model = (model_override or settings.nvidia_text_model).strip()

    if not api_key:
        return ReasonResult(
            reason=fallback_text,
            reason_source="template",
            latency_ms=0,
            error_type=None,
        )

    start = time.perf_counter()
    try:
        base_url = _validate_https_endpoint(settings.nvidia_base_url)
        url = f"{base_url}/chat/completions"
        payload_data = build_card_prompt_payload(card, product_name, unit_plural)
        user_prompt = (
            "Write a plain-English reason (1-2 sentences, <= 40 words) using ONLY "
            f"these exact card values:\n{json.dumps(payload_data, ensure_ascii=True)}"
        )
        request_body: dict[str, Any] = {
            "model": model,
            "messages": [
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": user_prompt},
            ],
            "temperature": 0.2,
            "max_tokens": 120,
            "stream": False,
        }
        if "nemotron" in model.lower():
            request_body["chat_template_kwargs"] = {"enable_thinking": False}
        headers = {
            "Authorization": f"Bearer {api_key}",
            "Content-Type": "application/json",
            "Accept": "application/json",
        }

        if http_post is not None:
            response = http_post(
                url,
                headers=headers,
                json=request_body,
                timeout=settings.nvidia_timeout_seconds,
            )
        else:
            with httpx.Client(timeout=settings.nvidia_timeout_seconds, verify=_SSL_CONTEXT) as client:
                response = client.post(url, headers=headers, json=request_body)

        latency_ms = int((time.perf_counter() - start) * 1000)

        if response.status_code == 429:
            return ReasonResult(
                reason=fallback_text,
                reason_source="template",
                latency_ms=latency_ms,
                error_type="http_429_rate_limit",
            )
        if response.status_code >= 400:
            return ReasonResult(
                reason=fallback_text,
                reason_source="template",
                latency_ms=latency_ms,
                error_type=f"http_{response.status_code}",
            )

        body = response.json()
        raw_content = (
            body.get("choices", [{}])[0]
            .get("message", {})
            .get("content", "")
        )
        cleaned = " ".join(str(raw_content).strip().strip('"').strip("'").split())
        valid, check_code = validate_card_reason(
            cleaned,
            card=card,
            product_name=product_name,
            unit_singular=unit_singular,
            unit_plural=unit_plural,
        )
        if not valid:
            return ReasonResult(
                reason=fallback_text,
                reason_source="template",
                latency_ms=latency_ms,
                error_type=f"guardrail_{check_code}",
            )
        return ReasonResult(
            reason=cleaned,
            reason_source="nvidia",
            latency_ms=latency_ms,
            error_type=None,
        )
    except httpx.TimeoutException:
        latency_ms = int((time.perf_counter() - start) * 1000)
        return ReasonResult(
            reason=fallback_text,
            reason_source="template",
            latency_ms=latency_ms,
            error_type="timeout",
        )
    except Exception as exc:
        latency_ms = int((time.perf_counter() - start) * 1000)
        return ReasonResult(
            reason=fallback_text,
            reason_source="template",
            latency_ms=latency_ms,
            error_type=type(exc).__name__,
        )


def enrich_cards_with_reasons(
    cards: list[dict[str, Any]],
    products_by_id: Mapping[str, Mapping[str, Any]],
    user_email: str,
    shop_id: str,
    card_date: date,
    settings: Settings,
    database: Database | None = None,
    firestore: FirestoreRepository | None = None,
    http_post: Callable[..., httpx.Response] | None = None,
    session_id: str = "",
) -> list[dict[str, Any]]:
    """Populate `reason` and `reasonSource` across up to 5 cards concurrently."""
    if not cards:
        return cards

    is_demo = shop_id == "shop-demo" or user_email.strip().lower() == "demo@shelfsense.app"
    if is_demo:
        actor_hash = f"demo_{session_id or user_hash_for_email(user_email)}"
        actor_cap = settings.nvidia_demo_session_cap
        actor_scope_date: str | None = "session"
    else:
        actor_hash = user_hash_for_email(user_email)
        actor_cap = settings.nvidia_daily_user_cap
        actor_scope_date = None

    api_configured = bool(settings.nvidia_api_key.strip())

    allowed_calls = 0
    if api_configured:
        allowed_calls = reserve_nvidia_calls(
            user_hash=actor_hash,
            shop_id=shop_id,
            usage_date=card_date,
            requested=len(cards),
            user_cap=actor_cap,
            global_cap=settings.nvidia_daily_global_cap,
            database=database,
            firestore=firestore,
            actor_scope_date=actor_scope_date,
        )

    def _process_index(idx: int) -> ReasonResult:
        card = cards[idx]
        if not api_configured or idx >= allowed_calls:
            return ReasonResult(
                reason=str(card.get("reason", "")),
                reason_source="template",
                latency_ms=0,
                error_type=None,
            )
        product = products_by_id.get(str(card.get("productId")), {})
        name = str(product.get("name") or card.get("productId") or "product")
        unit_singular = str(product.get("unit") or "unit")
        unit_plural = str(product.get("unit_plural") or product.get("unitPlural") or "units")
        return request_nvidia_card_reason(
            card=card,
            product_name=name,
            unit_singular=unit_singular,
            unit_plural=unit_plural,
            settings=settings,
            http_post=http_post,
        )

    max_workers = max(1, min(5, len(cards)))
    with ThreadPoolExecutor(max_workers=max_workers) as pool:
        results = list(pool.map(_process_index, range(len(cards))))

    for card, res in zip(cards, results):
        card["reason"] = res.reason
        card["reasonSource"] = res.reason_source
        if res.error_type is not None:
            log_ai_event(
                "nvidia_error",
                actor_hash,
                shop_id,
                {
                    "model": settings.nvidia_text_model,
                    "productId": card.get("productId"),
                    "errorType": res.error_type,
                    "latencyMs": res.latency_ms,
                },
                database=database,
                firestore=firestore,
            )
        log_ai_event(
            "card_shown",
            actor_hash,
            shop_id,
            {
                "product": card.get("productId"),
                "action": card.get("action"),
                "orderQty": card.get("quantity"),
                "reasonSource": res.reason_source,
                "latencyMs": res.latency_ms,
            },
            database=database,
            firestore=firestore,
        )

    return cards
