from __future__ import annotations

import json

from .db import Database, hash_token
from .firestore import FirestoreRepository


def migrate_shop_to_firestore(
    database: Database,
    host: str,
    project: str,
    shop_id: str,
    repository: FirestoreRepository | None = None,
) -> int:
    """Copy one shop's SQLite records into Firestore using emulator or ADC auth."""
    count = 0
    repository = repository or FirestoreRepository(host, project)
    with database.connection() as connection:
        products = connection.execute("SELECT * FROM products WHERE shop_id = ?", (shop_id,)).fetchall()
        for row in products:
            repository.put_document(
                f"shops/{shop_id}/products/{row['id']}",
                {
                    "name": row["name"],
                    "unit": row["unit"],
                    "unitPlural": row["unit_plural"],
                    "pack": row["pack"],
                    "unitCost": row["unit_cost"],
                    "shelfLifeDays": row["shelf_life_days"],
                    "unitWeightKg": row["unit_weight_kg"],
                    "image": row["image"],
                    "typicalDemand": row["typical_demand"],
                },
            )
            count += 1

        stock_checks = connection.execute(
            "SELECT * FROM stock_checks WHERE shop_id = ?", (shop_id,)
        ).fetchall()
        for row in stock_checks:
            values = {
                "requestId": row["request_id"],
                "productId": row["product_id"],
                "units": row["units"],
                "expiryDate": row["expiry_date"],
                "date": row["check_date"],
                "labelReadBy": row["label_read_by"],
                "checkedAt": row["checked_at"],
            }
            repository.put_document(f"shops/{shop_id}/stockChecks/{row['id']}", values)
            repository.put_document(
                f"shops/{shop_id}/stockCheckRequests/{hash_token(row['request_id'])}",
                {"requestId": row["request_id"], **values, "stockCheckId": row["id"]},
            )
            count += 2

        cards = connection.execute("SELECT * FROM cards WHERE shop_id = ?", (shop_id,)).fetchall()
        for row in cards:
            repository.put_document(
                f"shops/{shop_id}/cards/{row['id']}",
                {
                    "productId": row["product_id"],
                    "date": row["card_date"],
                    "action": row["action"],
                    "quantity": row["quantity"],
                    "discountPct": row["discount_pct"],
                    "reason": row["reason"],
                    "confidence": row["confidence"],
                    "expectedWasteIfNothing": row["expected_waste"],
                    "forecast": row["forecast"],
                    "unitsOnHand": row["units_on_hand"],
                    "daysToExpiry": row["days_to_expiry"],
                    "createdAt": row["created_at"],
                },
            )
            count += 1

        decisions = connection.execute("SELECT * FROM decisions WHERE shop_id = ?", (shop_id,)).fetchall()
        for row in decisions:
            repository.put_document(
                f"shops/{shop_id}/decisions/{row['id']}",
                {
                    "requestId": row["request_id"],
                    "actorEmail": row["actor_email"],
                    "cardId": row["card_id"],
                    "revision": row["revision"],
                    "decision": row["decision"],
                    "editedQuantity": row["edited_quantity"],
                    "editedAction": row["edited_action"],
                    "originalCard": json.loads(row["original_card_json"]),
                    "finalCard": json.loads(row["final_card_json"]),
                    "decidedAt": row["decided_at"],
                },
            )
            count += 1

        outcomes = connection.execute("SELECT * FROM outcomes WHERE shop_id = ?", (shop_id,)).fetchall()
        for row in outcomes:
            repository.put_document(
                f"shops/{shop_id}/outcomes/{row['id']}",
                {
                    "requestId": row["request_id"],
                    "cardId": row["card_id"],
                    "soldOut": None if row["sold_out"] is None else bool(row["sold_out"]),
                    "unitsSold": row["units_sold"],
                    "unitsWasted": row["units_wasted"],
                    "rating": row["rating"],
                    "recordedAt": row["recorded_at"],
                },
            )
            count += 1

        daily_kpis = connection.execute("SELECT * FROM daily_kpis WHERE shop_id = ?", (shop_id,)).fetchall()
        for row in daily_kpis:
            repository.put_document(
                f"shops/{shop_id}/dailyKpis/{row['metric_date']}",
                {
                    "date": row["metric_date"],
                    "cardCount": row["card_count"],
                    "outcomeCount": row["outcome_count"],
                    "unitsSold": row["units_sold"],
                    "unitsWasted": row["units_wasted"],
                    "stockouts": row["stockouts"],
                    "rightCount": row["right_count"],
                    "provenance": row["provenance"],
                    "updatedAt": row["updated_at"],
                },
            )
            count += 1

        users = connection.execute("SELECT * FROM allowlist WHERE shop_id = ?", (shop_id,)).fetchall()
        for user in users:
            repository.put_document(
                f"allowlist/{user['email'].lower()}",
                {
                    "email": user["email"].lower(),
                    "shopId": user["shop_id"],
                    "shopName": user["shop_name"],
                    "active": bool(user["active"]),
                    "isSynthetic": False,
                },
            )
            count += 1
        sessions = connection.execute("SELECT * FROM sessions WHERE shop_id = ?", (shop_id,)).fetchall()
        for session in sessions:
            repository.put_document(
                f"sessions/{session['token_hash']}",
                {
                    "email": session["email"],
                    "shopId": session["shop_id"],
                    "createdAt": session["created_at"],
                    "expiresAt": session["expires_at"],
                },
            )
            count += 1
        repository.put_document(f"shops/{shop_id}", {"migrated": True, "shopId": shop_id})
    return count
