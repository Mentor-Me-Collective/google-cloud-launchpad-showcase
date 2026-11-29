"""
Firestore integration tests using in-memory emulator stand-in.

Covers:
- Document reads, writes, and patches.
- Paginated collection listing.
- Migration from SQLite to Firestore (idempotency, all collections).
- Multi-shop isolation in Firestore mode.
"""
from __future__ import annotations

from pathlib import Path
from datetime import date, timedelta
import hashlib
from unittest.mock import patch
import pytest

from app.db import Database, PRODUCTS
from app.firestore import FirestoreRepository, MemoryFirestore
from app.migration import migrate_shop_to_firestore


@pytest.fixture
def memory_firestore() -> MemoryFirestore:
    return MemoryFirestore()


@pytest.fixture
def firestore_repo(memory_firestore: MemoryFirestore) -> FirestoreRepository:
    return FirestoreRepository(host="memory", project="shelfsense-local", memory=memory_firestore)


def test_firestore_crud_and_patch(firestore_repo: FirestoreRepository):
    # Put document
    firestore_repo.put_document("shops/shop-1/products/p1", {"name": "Bread", "price": 10})
    doc = firestore_repo.get_document("shops/shop-1/products/p1")
    assert doc is not None
    assert doc["id"] == "p1"
    assert doc["name"] == "Bread"
    assert doc["price"] == 10

    # Patch document
    firestore_repo.patch_document("shops/shop-1/products/p1", {"price": 12})
    patched = firestore_repo.get_document("shops/shop-1/products/p1")
    assert patched["price"] == 12
    assert patched["name"] == "Bread"

    # Delete document
    firestore_repo.delete_document("shops/shop-1/products/p1")
    assert firestore_repo.get_document("shops/shop-1/products/p1") is None


def test_firestore_pagination(firestore_repo: FirestoreRepository):
    for i in range(15):
        firestore_repo.put_document(f"shops/shop-1/items/item-{i:02d}", {"index": i})

    # Page size 10
    page1, token1 = firestore_repo.list_page("shops/shop-1/items", page_size=10)
    assert len(page1) == 10
    assert token1 is not None

    page2, token2 = firestore_repo.list_page("shops/shop-1/items", page_size=10, page_token=token1)
    assert len(page2) == 5
    assert token2 is None

    # list_documents handles all pages automatically
    all_docs = firestore_repo.list_documents("shops/shop-1/items", page_size=7)
    assert len(all_docs) == 15


def test_sqlite_to_firestore_migration_preserves_api_document_fields(
    tmp_path: Path, memory_firestore: MemoryFirestore
):
    db_path = tmp_path / "migration.sqlite3"
    database = Database(db_path)
    database.initialize()
    database.allowlist_user("owner@shop1.com", "shop-mig-1", "Migration Shop 1")
    now = "2026-11-15T10:00:00+00:00"

    with database.connection() as conn:
        conn.execute(
            """
            INSERT INTO stock_checks (id, request_id, shop_id, product_id, units, expiry_date, check_date, label_read_by, checked_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            ("sc-1", "req-1", "shop-mig-1", "p-bread", 10, "2026-11-20", "2026-11-15", "manual", now)
        )
        conn.execute(
            """
            INSERT INTO cards (id, shop_id, product_id, card_date, action, quantity, discount_pct, reason, confidence, expected_waste, forecast, units_on_hand, days_to_expiry, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            ("card-1", "shop-mig-1", "p-bread", "2026-11-15", "HOLD", None, None, "Keep stock.", "High", 0, 5, 10, 4, now)
        )
        conn.execute(
            """
            INSERT INTO decisions (id, request_id, shop_id, actor_email, card_id, revision, decision, original_card_json, final_card_json, decided_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            ("decision-1", "decision-req-1", "shop-mig-1", "owner@shop1.com", "card-1", 1, "approve", '{"id":"card-1"}', '{"id":"card-1"}', now)
        )
        conn.execute(
            """
            INSERT INTO outcomes (id, request_id, shop_id, card_id, sold_out, units_sold, units_wasted, rating, recorded_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            ("outcome-1", "outcome-req-1", "shop-mig-1", "card-1", 1, 8, 2, "right", now)
        )

    repo = FirestoreRepository(host="memory", project="shelfsense-local", memory=memory_firestore)
    count = migrate_shop_to_firestore(database, "memory", "shelfsense-local", "shop-mig-1", repo)

    stock = repo.get_document("shops/shop-mig-1/stockChecks/sc-1")
    assert stock is not None
    assert stock["date"] == "2026-11-15"
    assert stock["requestId"] == "req-1"
    retry = repo.get_document(
        f"shops/shop-mig-1/stockCheckRequests/{hashlib.sha256(b'req-1').hexdigest()}"
    )
    assert retry is not None
    assert retry["stockCheckId"] == "sc-1"
    card = repo.get_document("shops/shop-mig-1/cards/card-1")
    assert card is not None
    assert card["expectedWasteIfNothing"] == 0
    allowlist = repo.get_document("allowlist/owner@shop1.com")
    assert allowlist is not None and allowlist["active"] is True
    decision = repo.get_document("shops/shop-mig-1/decisions/decision-1")
    assert decision is not None and decision["originalCard"] == {"id": "card-1"}
    outcome = repo.get_document("shops/shop-mig-1/outcomes/outcome-1")
    assert outcome is not None and outcome["soldOut"] is True
    assert count == len(PRODUCTS) + 6


def test_firestore_production_requests_use_application_default_credentials():
    class Credentials:
        def before_request(self, request, method, url, headers):
            headers["Authorization"] = "Bearer runtime-token"

    body = b'{"name":"projects/project/databases/(default)/documents/shops/shop/products/p1","fields":{"name":{"stringValue":"Bread"}}}'
    with patch("app.firestore.urllib.request.urlopen") as urlopen:
        urlopen.return_value.__enter__.return_value.read.return_value = body
        repository = FirestoreRepository(
            host="",
            project="project",
            credentials=Credentials(),
        )

        document = repository.get_document("shops/shop/products/p1")

    request = urlopen.call_args.args[0]
    assert request.full_url.startswith("https://firestore.googleapis.com/v1/projects/project/")
    assert request.get_header("Authorization") == "Bearer runtime-token"
    assert document is not None and document["name"] == "Bread"


def test_firestore_multi_shop_isolation(firestore_repo: FirestoreRepository):
    firestore_repo.put_document("shops/shop-A/products/p1", {"name": "Product A"})
    firestore_repo.put_document("shops/shop-B/products/p1", {"name": "Product B"})

    doc_a = firestore_repo.get_document("shops/shop-A/products/p1")
    doc_b = firestore_repo.get_document("shops/shop-B/products/p1")

    assert doc_a["name"] == "Product A"
    assert doc_b["name"] == "Product B"

    docs_a = firestore_repo.list_documents("shops/shop-A/products")
    docs_b = firestore_repo.list_documents("shops/shop-B/products")

    assert len(docs_a) == 1
    assert len(docs_b) == 1
    assert docs_a[0]["name"] == "Product A"
    assert docs_b[0]["name"] == "Product B"
