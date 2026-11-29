from __future__ import annotations

import hashlib
import json
import sqlite3
from contextlib import contextmanager
from datetime import UTC, date, datetime, timedelta
from pathlib import Path
from typing import Any, Iterator

from .config import Settings

PRODUCTS: tuple[dict[str, Any], ...] = (
    {
        "id": "p-bread",
        "name": "Agege bread",
        "unit": "loaf",
        "unitPlural": "loaves",
        "pack": "Large sliced loaf",
        "unitCost": 1200,
        "shelfLifeDays": 4,
        "unitWeightKg": 0.5,
        "image": "bread",
        "typicalDemand": 5,
    },
    {
        "id": "p-tomatoes",
        "name": "Tomatoes",
        "unit": "kg",
        "unitPlural": "kg",
        "pack": "Sold by the kg",
        "unitCost": 1800,
        "shelfLifeDays": 6,
        "unitWeightKg": 1,
        "image": "tomatoes",
        "typicalDemand": 9,
    },
    {
        "id": "p-milk",
        "name": "Fresh milk",
        "unit": "carton",
        "unitPlural": "cartons",
        "pack": "1 L carton",
        "unitCost": 2200,
        "shelfLifeDays": 7,
        "unitWeightKg": 1,
        "image": "milk",
        "typicalDemand": 10,
    },
    {
        "id": "p-yoghurt",
        "name": "Yoghurt",
        "unit": "cup",
        "unitPlural": "cups",
        "pack": "315 ml strawberry cup",
        "unitCost": 900,
        "shelfLifeDays": 10,
        "unitWeightKg": 0.33,
        "image": "yoghurt",
        "typicalDemand": 14,
    },
    {
        "id": "p-eggs",
        "name": "Eggs",
        "unit": "crate",
        "unitPlural": "crates",
        "pack": "Crate of 30",
        "unitCost": 5500,
        "shelfLifeDays": 21,
        "unitWeightKg": 1.8,
        "image": "eggs",
        "typicalDemand": 3,
    },
)

DEMO_HISTORY_DAYS = 28


def demo_history_records(shop_id: str, today: date) -> list[dict[str, Any]]:
    templates = (
        {
            "productId": "p-bread",
            "units": 5,
            "expiryDays": 3,
            "action": "ORDER",
            "quantity": 6,
            "discountPct": None,
            "forecast": 5.0,
            "expectedWasteIfNothing": 0,
            "unitsWasted": 0,
            "unitsSold": 5,
            "reason": "Daily delivery keeps bread fresh; order about 6 loaves for one day of demand.",
            "confidence": "High",
        },
        {
            "productId": "p-milk",
            "units": 5,
            "expiryDays": 4,
            "action": "ORDER",
            "quantity": 30,
            "discountPct": None,
            "forecast": 10.0,
            "expectedWasteIfNothing": 0,
            "unitsWasted": 0,
            "unitsSold": 10,
            "reason": "Order buffer for demand until the next delivery.",
            "confidence": "Medium",
        },
        {
            "productId": "p-tomatoes",
            "units": 10,
            "expiryDays": 3,
            "action": "MOVE_TO_FRONT",
            "quantity": 22,
            "discountPct": None,
            "forecast": 9.0,
            "expectedWasteIfNothing": 1,
            "unitsWasted": 0,
            "unitsSold": 8,
            "reason": "Move the earliest-expiry stock to the front.",
            "confidence": "Medium",
        },
        {
            "productId": "p-yoghurt",
            "units": 15,
            "expiryDays": 8,
            "action": "HOLD",
            "quantity": 84,
            "discountPct": None,
            "forecast": 14.0,
            "expectedWasteIfNothing": 0,
            "unitsWasted": 0,
            "unitsSold": 14,
            "reason": "Stock covers forecast demand until the next delivery.",
            "confidence": "High",
        },
        {
            "productId": "p-eggs",
            "units": 5,
            "expiryDays": 18,
            "action": "HOLD",
            "quantity": 18,
            "discountPct": None,
            "forecast": 3.0,
            "expectedWasteIfNothing": 0,
            "unitsWasted": 0,
            "unitsSold": 3,
            "reason": "Stock covers forecast demand until the next delivery.",
            "confidence": "High",
        },
    )
    records: list[dict[str, Any]] = []
    for back in range(DEMO_HISTORY_DAYS, 0, -1):
        card_date = today - timedelta(days=back)
        next_day = card_date + timedelta(days=1)
        created_at = datetime.combine(card_date, datetime.min.time(), tzinfo=UTC).isoformat()
        recorded_at = datetime.combine(next_day, datetime.min.time(), tzinfo=UTC).isoformat()
        for item in templates:
            product_id = item["productId"]
            stock_id = f"sc-{card_date.isoformat()}-{product_id}"
            card_id = f"{shop_id}-{card_date.isoformat()}-{product_id}"
            decision_id = f"d-{card_date.isoformat()}-{product_id}"
            outcome_id = f"o-{card_date.isoformat()}-{product_id}"
            card = {
                "id": card_id,
                "productId": product_id,
                "date": card_date.isoformat(),
                "action": item["action"],
                "quantity": item["quantity"],
                "discountPct": item["discountPct"],
                "reason": item["reason"],
                "confidence": item["confidence"],
                "expectedWasteIfNothing": item["expectedWasteIfNothing"],
                "forecast": item["forecast"],
                "unitsOnHand": item["units"],
                "daysToExpiry": item["expiryDays"],
            }
            records.append({
                "stock": {
                    "id": stock_id,
                    "requestId": f"req-{stock_id}",
                    "productId": product_id,
                    "units": item["units"],
                    "expiryDate": (card_date + timedelta(days=item["expiryDays"])).isoformat(),
                    "date": card_date.isoformat(),
                    "labelReadBy": "manual",
                    "checkedAt": created_at,
                },
                "card": card,
                "decision": {
                    "id": decision_id,
                    "requestId": f"req-{decision_id}",
                    "actorEmail": "demo@shelfsense.app",
                    "cardId": card_id,
                    "revision": 1,
                    "decision": "approve",
                    "editedQuantity": None,
                    "editedAction": None,
                    "originalCard": card,
                    "finalCard": card,
                    "decidedAt": recorded_at,
                },
                "outcome": {
                    "id": outcome_id,
                    "requestId": f"req-{outcome_id}",
                    "cardId": card_id,
                    "soldOut": False,
                    "unitsSold": item["unitsSold"],
                    "unitsWasted": item["unitsWasted"],
                    "rating": "right",
                    "recordedAt": recorded_at,
                },
            })
    return records

SCHEMA = """
PRAGMA foreign_keys = ON;
CREATE TABLE IF NOT EXISTS allowlist (
    email TEXT PRIMARY KEY COLLATE NOCASE,
    shop_id TEXT NOT NULL,
    shop_name TEXT NOT NULL,
    active INTEGER NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS sessions (
    token_hash TEXT PRIMARY KEY,
    email TEXT NOT NULL COLLATE NOCASE,
    shop_id TEXT NOT NULL,
    created_at TEXT NOT NULL,
    expires_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS products (
    shop_id TEXT NOT NULL,
    id TEXT NOT NULL,
    name TEXT NOT NULL,
    unit TEXT NOT NULL,
    unit_plural TEXT NOT NULL,
    pack TEXT NOT NULL,
    unit_cost REAL NOT NULL,
    shelf_life_days INTEGER NOT NULL,
    unit_weight_kg REAL NOT NULL,
    image TEXT NOT NULL,
    typical_demand REAL NOT NULL,
    PRIMARY KEY (shop_id, id)
);
CREATE TABLE IF NOT EXISTS stock_checks (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL,
    shop_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    units INTEGER NOT NULL,
    expiry_date TEXT NOT NULL,
    check_date TEXT NOT NULL,
    label_read_by TEXT NOT NULL DEFAULT 'manual',
    checked_at TEXT NOT NULL,
    UNIQUE (shop_id, request_id),
    FOREIGN KEY (shop_id, product_id) REFERENCES products(shop_id, id)
);
CREATE INDEX IF NOT EXISTS stock_checks_shop_date
    ON stock_checks(shop_id, check_date, product_id, checked_at);
CREATE TABLE IF NOT EXISTS stock_check_requests (
    shop_id TEXT NOT NULL,
    request_id TEXT NOT NULL,
    response_json TEXT NOT NULL,
    PRIMARY KEY (shop_id, request_id)
);
CREATE TABLE IF NOT EXISTS cards (
    id TEXT PRIMARY KEY,
    shop_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    card_date TEXT NOT NULL,
    action TEXT NOT NULL,
    quantity INTEGER,
    discount_pct INTEGER,
    reason TEXT NOT NULL,
    reason_source TEXT NOT NULL DEFAULT 'template',
    confidence TEXT NOT NULL,
    expected_waste INTEGER NOT NULL,
    forecast REAL NOT NULL,
    units_on_hand INTEGER NOT NULL,
    days_to_expiry INTEGER NOT NULL,
    created_at TEXT NOT NULL,
    UNIQUE (shop_id, product_id, card_date),
    FOREIGN KEY (shop_id, product_id) REFERENCES products(shop_id, id)
);
CREATE TABLE IF NOT EXISTS decisions (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL,
    shop_id TEXT NOT NULL,
    actor_email TEXT NOT NULL,
    card_id TEXT NOT NULL,
    revision INTEGER NOT NULL,
    decision TEXT NOT NULL,
    edited_quantity INTEGER,
    edited_action TEXT,
    original_card_json TEXT NOT NULL,
    final_card_json TEXT NOT NULL,
    decided_at TEXT NOT NULL,
    UNIQUE (shop_id, request_id),
    FOREIGN KEY (card_id) REFERENCES cards(id)
);
CREATE INDEX IF NOT EXISTS decisions_shop_card_revision
    ON decisions(shop_id, card_id, revision);
CREATE TABLE IF NOT EXISTS outcomes (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL,
    shop_id TEXT NOT NULL,
    card_id TEXT NOT NULL,
    sold_out INTEGER,
    units_sold INTEGER,
    units_wasted INTEGER,
    rating TEXT NOT NULL,
    recorded_at TEXT NOT NULL,
    UNIQUE (shop_id, request_id),
    FOREIGN KEY (card_id) REFERENCES cards(id)
);
CREATE INDEX IF NOT EXISTS outcomes_shop_card_recorded
    ON outcomes(shop_id, card_id, recorded_at);
CREATE TABLE IF NOT EXISTS daily_kpis (
    shop_id TEXT NOT NULL,
    metric_date TEXT NOT NULL,
    card_count INTEGER NOT NULL,
    outcome_count INTEGER NOT NULL,
    units_sold INTEGER NOT NULL,
    units_wasted INTEGER NOT NULL,
    stockouts INTEGER NOT NULL,
    right_count INTEGER NOT NULL,
    provenance TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    PRIMARY KEY (shop_id, metric_date)
);
CREATE TABLE IF NOT EXISTS nvidia_usage (
    user_hash TEXT NOT NULL,
    usage_date TEXT NOT NULL,
    nvidia_calls INTEGER NOT NULL DEFAULT 0,
    updated_at TEXT NOT NULL,
    PRIMARY KEY (user_hash, usage_date)
);
CREATE TABLE IF NOT EXISTS ai_audit_log (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    logged_at TEXT NOT NULL,
    user_hash TEXT NOT NULL,
    event TEXT NOT NULL,
    shop_id TEXT NOT NULL,
    details_json TEXT NOT NULL
);
"""


def utc_now() -> datetime:
    return datetime.now(UTC).replace(microsecond=0)


def iso_now() -> str:
    return utc_now().isoformat()


def hash_token(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


class Database:
    def __init__(self, path: Path):
        self.path = path

    def connect(self) -> sqlite3.Connection:
        if str(self.path) != ":memory:":
            self.path.parent.mkdir(parents=True, exist_ok=True)
        connection = sqlite3.connect(str(self.path), timeout=10)
        connection.row_factory = sqlite3.Row
        connection.execute("PRAGMA foreign_keys = ON")
        connection.execute("PRAGMA busy_timeout = 10000")
        return connection

    @contextmanager
    def connection(self) -> Iterator[sqlite3.Connection]:
        connection = self.connect()
        try:
            yield connection
            connection.commit()
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def initialize(self) -> None:
        with self.connection() as connection:
            connection.executescript(SCHEMA)
            self._migrate_legacy_schema(connection)

    @staticmethod
    def _migrate_legacy_schema(connection: sqlite3.Connection) -> None:
        """Apply additive migrations to databases created by earlier local builds."""
        columns = {row[1] for row in connection.execute("PRAGMA table_info(decisions)").fetchall()}
        if "actor_email" not in columns:
            # Existing decisions predate actor attribution. Preserve them and use
            # an explicit empty value rather than failing every new decision write.
            connection.execute("ALTER TABLE decisions ADD COLUMN actor_email TEXT NOT NULL DEFAULT ''")
        card_columns = {row[1] for row in connection.execute("PRAGMA table_info(cards)").fetchall()}
        if "reason_source" not in card_columns:
            connection.execute("ALTER TABLE cards ADD COLUMN reason_source TEXT NOT NULL DEFAULT 'template'")

    def allowlist_user(self, email: str, shop_id: str, shop_name: str) -> None:
        normalized_email = email.strip().lower()
        if not normalized_email or "@" not in normalized_email:
            raise ValueError("A valid email address is required.")
        if not shop_id.strip() or not shop_name.strip():
            raise ValueError("Shop ID and shop name are required.")
        with self.connection() as connection:
            connection.execute(
                """
                INSERT INTO allowlist(email, shop_id, shop_name, active)
                VALUES (?, ?, ?, 1)
                ON CONFLICT(email) DO UPDATE SET
                    shop_id = excluded.shop_id,
                    shop_name = excluded.shop_name,
                    active = 1
                """,
                (normalized_email, shop_id.strip(), shop_name.strip()),
            )
            for product in PRODUCTS:
                connection.execute(
                    """
                    INSERT OR IGNORE INTO products(
                        shop_id, id, name, unit, unit_plural, pack, unit_cost,
                        shelf_life_days, unit_weight_kg, image, typical_demand
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        shop_id.strip(),
                        product["id"],
                        product["name"],
                        product["unit"],
                        product["unitPlural"],
                        product["pack"],
                        product["unitCost"],
                        product["shelfLifeDays"],
                        product["unitWeightKg"],
                        product["image"],
                        product["typicalDemand"],
                    ),
                )

    def seed_demo_shop(self, shop_id: str = "shop-demo") -> None:
        """Seed sample stock checks, action cards, decisions, and outcomes for the demo shop."""
        today = date.today()
        now_str = iso_now()
        with self.transaction() as connection:
            existing = connection.execute("SELECT COUNT(*) FROM stock_checks WHERE shop_id = ?", (shop_id,)).fetchone()[0]

            for record in demo_history_records(shop_id, today):
                stock = record["stock"]
                card = record["card"]
                decision = record["decision"]
                outcome = record["outcome"]
                connection.execute(
                    """
                    INSERT OR IGNORE INTO stock_checks (id, request_id, shop_id, product_id, units, expiry_date, check_date, label_read_by, checked_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'manual', ?)
                    """,
                    (
                        stock["id"],
                        stock["requestId"],
                        shop_id,
                        stock["productId"],
                        stock["units"],
                        stock["expiryDate"],
                        stock["date"],
                        stock["checkedAt"],
                    ),
                )
                connection.execute(
                    """
                    INSERT OR IGNORE INTO cards (id, shop_id, product_id, card_date, action, quantity, discount_pct, reason, confidence, expected_waste, forecast, units_on_hand, days_to_expiry, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        card["id"],
                        shop_id,
                        card["productId"],
                        card["date"],
                        card["action"],
                        card["quantity"],
                        card["discountPct"],
                        card["reason"],
                        card["confidence"],
                        card["expectedWasteIfNothing"],
                        card["forecast"],
                        card["unitsOnHand"],
                        card["daysToExpiry"],
                        stock["checkedAt"],
                    ),
                )
                connection.execute(
                    """
                    INSERT OR IGNORE INTO decisions (id, request_id, shop_id, actor_email, card_id, revision, decision, edited_quantity, edited_action, original_card_json, final_card_json, decided_at)
                    VALUES (?, ?, ?, 'demo@shelfsense.app', ?, 1, 'approve', NULL, NULL, ?, ?, ?)
                    """,
                    (
                        decision["id"],
                        decision["requestId"],
                        shop_id,
                        decision["cardId"],
                        json.dumps(decision["originalCard"]),
                        json.dumps(decision["finalCard"]),
                        decision["decidedAt"],
                    ),
                )
                connection.execute(
                    """
                    INSERT OR IGNORE INTO outcomes (id, request_id, shop_id, card_id, sold_out, units_sold, units_wasted, rating, recorded_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        outcome["id"],
                        outcome["requestId"],
                        shop_id,
                        outcome["cardId"],
                        int(outcome["soldOut"]),
                        outcome["unitsSold"],
                        outcome["unitsWasted"],
                        outcome["rating"],
                        outcome["recordedAt"],
                    ),
                )

            if existing > 0:
                return

            # Seed today's stock checks & action cards so the demo user immediately sees active cards
            t_cards = [
                ("p-bread", 0, 3, "ORDER", 6, None, 5.0, 0, 3, "About 5 loaves are expected before the next delivery; order 6 for daily coverage.", "High", 0),
                ("p-tomatoes", 12, 2, "MOVE_TO_FRONT", 22, None, 9.0, 12, 2, "1 kg may expire before selling; move the earliest-expiry stock to the front.", "Medium", 1),
                ("p-milk", 4, 5, "ORDER", 30, None, 10.0, 4, 5, "Order to cover demand until the next delivery.", "Medium", 0),
                ("p-yoghurt", 15, 8, "HOLD", 84, None, 14.0, 15, 8, "15 units cover forecast demand until the next delivery.", "High", 0),
                ("p-eggs", 5, 18, "HOLD", 18, None, 3.0, 5, 18, "5 crates cover forecast demand until the next delivery.", "High", 0),
            ]
            for pid, units, exp_days, action, qty, disc, fc, uoh, dte, reason, conf, exp_waste in t_cards:
                sc_id = f"sc-{today.isoformat()}-{pid}"
                c_id = f"{shop_id}-{today.isoformat()}-{pid}"
                exp_date = (today + timedelta(days=exp_days)).isoformat()
                connection.execute(
                    """
                    INSERT OR IGNORE INTO stock_checks (id, request_id, shop_id, product_id, units, expiry_date, check_date, label_read_by, checked_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'manual', ?)
                    """,
                    (sc_id, f"req-{sc_id}", shop_id, pid, units, exp_date, today.isoformat(), now_str),
                )
                connection.execute(
                    """
                    INSERT OR IGNORE INTO cards (id, shop_id, product_id, card_date, action, quantity, discount_pct, reason, confidence, expected_waste, forecast, units_on_hand, days_to_expiry, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (c_id, shop_id, pid, today.isoformat(), action, qty, disc, reason, conf, exp_waste, fc, uoh, dte, now_str),
                )

    def disable_allowlisted_user(self, email: str) -> bool:
        normalized_email = email.strip().lower()
        with self.transaction() as connection:
            cursor = connection.execute(
                "UPDATE allowlist SET active = 0 WHERE email = ? COLLATE NOCASE",
                (normalized_email,),
            )
            if cursor.rowcount:
                connection.execute(
                    "DELETE FROM sessions WHERE email = ? COLLATE NOCASE",
                    (normalized_email,),
                )
            return cursor.rowcount > 0

    @staticmethod
    def add_session(
        connection: sqlite3.Connection,
        token: str,
        email: str,
        shop_id: str,
        expires_at: datetime,
    ) -> None:
        connection.execute(
            """
            INSERT INTO sessions(token_hash, email, shop_id, created_at, expires_at)
            VALUES (?, ?, ?, ?, ?)
            """,
            (hash_token(token), email.lower(), shop_id, iso_now(), expires_at.isoformat()),
        )

    @staticmethod
    def date_expiry_limit(today: date, days: int) -> date:
        return today + timedelta(days=days)

    @staticmethod
    def json_dump(value: Any) -> str:
        return json.dumps(value, separators=(",", ":"), sort_keys=True)

    @staticmethod
    def json_load(value: str) -> Any:
        return json.loads(value)

    @contextmanager
    def transaction(self) -> Iterator[sqlite3.Connection]:
        connection = self.connect()
        try:
            connection.execute("BEGIN IMMEDIATE")
            yield connection
            connection.commit()
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()
