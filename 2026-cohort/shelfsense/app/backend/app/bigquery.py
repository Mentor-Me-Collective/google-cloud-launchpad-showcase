from __future__ import annotations

import json
from datetime import date
from pathlib import Path
from typing import Any

from .db import Database, iso_now
from .firestore import FirestoreRepository


def export_daily_aggregates(
    database: Database | None,
    export_dir: Path,
    metric_date: date,
    repository: FirestoreRepository | None = None,
) -> Path:
    """Write one JSONL file that a BigQuery load job can ingest locally."""
    export_dir.mkdir(parents=True, exist_ok=True)
    rows: list[dict[str, Any]] = []
    if repository is not None:
        for shop in repository.list_documents("shops"):
            shop_id = shop.get("id")
            if not shop_id:
                continue
            kpis = [
                row
                for row in repository.list_documents(f"shops/{shop_id}/dailyKpis")
                if row.get("metricDate") == metric_date.isoformat()
            ]
            rows.extend({"shopId": shop_id, **row, "exportedAt": iso_now()} for row in kpis)
    if database is not None:
        with database.connection() as connection:
            sqlite_rows = connection.execute(
                "SELECT * FROM daily_kpis WHERE metric_date = ?",
                (metric_date.isoformat(),),
            ).fetchall()
        for row in sqlite_rows:
            rows.append(
                {
                    "shopId": row["shop_id"],
                    "metricDate": row["metric_date"],
                    "cardCount": row["card_count"],
                    "outcomeCount": row["outcome_count"],
                    "unitsSold": row["units_sold"],
                    "unitsWasted": row["units_wasted"],
                    "stockouts": row["stockouts"],
                    "rightCount": row["right_count"],
                    "provenance": row["provenance"],
                    "updatedAt": row["updated_at"],
                    "exportedAt": iso_now(),
                }
            )
    path = export_dir / f"daily_kpis_{metric_date.isoformat()}.jsonl"
    path.write_text("\n".join(json.dumps(row, sort_keys=True) for row in rows), encoding="utf-8")
    return path
