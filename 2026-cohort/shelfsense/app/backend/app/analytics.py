from __future__ import annotations

import sqlite3
from datetime import date

from .db import Database, iso_now
from .domain import score_outcome
from .firestore import FirestoreRepository


def build_daily_kpis(
    database: Database | None,
    metric_date: date,
    repository: FirestoreRepository | None = None,
) -> int:
    """Rebuild one local day's KPI row per shop; safe to rerun for the same date."""
    if repository is not None and database is None:
        written = 0
        shops = repository.list_documents("shops")
        for shop in shops:
            shop_id = shop.get("id")
            if not shop_id:
                continue
            cards = [row for row in repository.list_documents(f"shops/{shop_id}/cards") if row.get("date") == metric_date.isoformat()]
            outcomes = repository.list_documents(f"shops/{shop_id}/outcomes")
            latest: dict[str, dict] = {}
            for outcome in outcomes:
                card_id = str(outcome.get("cardId"))
                if card_id not in latest or str(outcome.get("recordedAt", "")) >= str(latest[card_id].get("recordedAt", "")):
                    latest[card_id] = outcome
            scored = [latest[card["id"]] for card in cards if card.get("id") in latest]
            payload = {
                "metricDate": metric_date.isoformat(),
                "cardCount": len(cards),
                "outcomeCount": len(scored),
                "unitsSold": sum(int(row.get("unitsSold") or 0) for row in scored),
                "unitsWasted": sum(int(row.get("unitsWasted") or 0) for row in scored),
                "stockouts": sum(int(bool(row.get("soldOut"))) for row in scored),
                "rightCount": sum(1 for row in scored if row.get("rating") == "right"),
                "provenance": "firestore_observed",
                "updatedAt": iso_now(),
            }
            repository.put_document(f"shops/{shop_id}/dailyKpis/{metric_date.isoformat()}", payload)
            written += 1
        return written
    if database is None:
        return 0
    with database.transaction() as connection:
        shops = connection.execute(
            "SELECT DISTINCT shop_id FROM cards WHERE card_date = ?",
            (metric_date.isoformat(),),
        ).fetchall()
        written = 0
        for shop in shops:
            shop_id = shop["shop_id"]
            rows = connection.execute(
                """
                SELECT c.id, c.expected_waste, o.sold_out, o.units_sold,
                       o.units_wasted, o.rating, o.recorded_at
                FROM cards AS c
                LEFT JOIN outcomes AS o
                  ON o.id = (
                    SELECT latest.id FROM outcomes AS latest
                    WHERE latest.shop_id = c.shop_id AND latest.card_id = c.id
                    ORDER BY latest.recorded_at DESC, latest.id DESC LIMIT 1
                  )
                WHERE c.shop_id = ? AND c.card_date = ?
                """,
                (shop_id, metric_date.isoformat()),
            ).fetchall()
            outcomes = [row for row in rows if row["recorded_at"] is not None]
            units_sold = sum(row["units_sold"] or 0 for row in outcomes)
            units_wasted = sum(row["units_wasted"] or 0 for row in outcomes)
            stockouts = sum(int(bool(row["sold_out"])) for row in outcomes)
            right_count = 0
            for row in outcomes:
                score = score_outcome(
                    None if row["sold_out"] is None else bool(row["sold_out"]),
                    row["units_wasted"],
                    row["expected_waste"],
                )
                right_count += int(score == "right")
            connection.execute(
                """
                INSERT INTO daily_kpis(
                    shop_id, metric_date, card_count, outcome_count, units_sold,
                    units_wasted, stockouts, right_count, provenance, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'local_observed', ?)
                ON CONFLICT(shop_id, metric_date) DO UPDATE SET
                    card_count = excluded.card_count,
                    outcome_count = excluded.outcome_count,
                    units_sold = excluded.units_sold,
                    units_wasted = excluded.units_wasted,
                    stockouts = excluded.stockouts,
                    right_count = excluded.right_count,
                    provenance = excluded.provenance,
                    updated_at = excluded.updated_at
                """,
                (
                    shop_id,
                    metric_date.isoformat(),
                    len(rows),
                    len(outcomes),
                    units_sold,
                    units_wasted,
                    stockouts,
                    right_count,
                    iso_now(),
                ),
            )
            written += 1
    return written


def read_daily_kpi(
    connection: sqlite3.Connection, shop_id: str, metric_date: date
) -> sqlite3.Row | None:
    return connection.execute(
        "SELECT * FROM daily_kpis WHERE shop_id = ? AND metric_date = ?",
        (shop_id, metric_date.isoformat()),
    ).fetchone()
