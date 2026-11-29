from __future__ import annotations

import argparse
import json
from datetime import date

from .analytics import build_daily_kpis
from .bigquery import export_daily_aggregates
from .config import Settings
from .db import Database
from .firestore import FirestoreRepository
from .identity import AllowlistEntry, FirestoreIdentityStore, SqliteIdentityStore
from .migration import migrate_shop_to_firestore
from .pubsub import PubSubConsumer


def main() -> None:
    parser = argparse.ArgumentParser(description="ShelfSense local backend utilities")
    commands = parser.add_subparsers(dest="command", required=True)

    allowlist = commands.add_parser("allowlist", help="Manage local authorized users")
    allowlist.add_argument("action", choices=["add", "remove"])
    allowlist.add_argument("--email", required=True)
    allowlist.add_argument("--shop-id")
    allowlist.add_argument("--shop-name")

    analytics = commands.add_parser("analytics", help="Rebuild local daily KPI rows")
    settings = Settings.from_env()
    analytics.add_argument("--date", default=settings.local_date().isoformat())

    migrate = commands.add_parser("migrate-firestore", help="Copy one SQLite shop into Firestore emulator")
    migrate.add_argument("--shop-id", required=True)
    verify = commands.add_parser("verify-firestore", help="Count migrated Firestore collections")
    verify.add_argument("--shop-id", required=True)
    consume = commands.add_parser("consume-events", help="Pull Pub/Sub emulator events with retry/DLQ")
    export = commands.add_parser("export-bigquery", help="Export daily KPI aggregates as BigQuery JSONL")
    export.add_argument("--date", default=settings.local_date().isoformat())

    args = parser.parse_args()
    settings = Settings.from_env()
    database = Database(settings.database_path)
    repository = None
    if settings.firestore_emulator_host or settings.data_backend == "firestore":
        repository = FirestoreRepository(settings.firestore_emulator_host, settings.google_cloud_project)
    identity = FirestoreIdentityStore(repository) if settings.data_backend == "firestore" and repository else SqliteIdentityStore(database)
    if settings.data_backend != "firestore":
        database.initialize()

    if args.command == "allowlist":
        if args.action == "add":
            if not args.shop_id or not args.shop_name:
                parser.error("--shop-id and --shop-name are required when adding an allow-list entry.")
            identity.upsert_allowlist(AllowlistEntry(args.email.strip().lower(), args.shop_id, args.shop_name, True))
            print(f"Allow-listed {args.email.strip().lower()} for shop {args.shop_id}.")
        elif identity.disable_allowlist(args.email):
            print(f"Disabled access for {args.email.strip().lower()}.")
        else:
            parser.error(f"No allow-list entry exists for {args.email.strip().lower()}.")
    elif args.command == "analytics":
        target = date.fromisoformat(args.date)
        count = build_daily_kpis(database if settings.data_backend != "firestore" else None, target, repository)
        print(f"Updated {count} daily KPI row(s) for {target.isoformat()}.")
    elif args.command == "consume-events":
        consumer = PubSubConsumer(settings.pubsub_emulator_host, settings.google_cloud_project)
        results = {topic: consumer.consume(topic, lambda payload: None) for topic in ("stock-checks", "cards", "outcomes", "forecasts")}
        print(json.dumps(results, sort_keys=True))
    elif args.command == "export-bigquery":
        target = date.fromisoformat(args.date)
        path = export_daily_aggregates(database if settings.data_backend != "firestore" else None, settings.database_path.parent / "bigquery", target, repository)
        print(path)
    elif args.command == "migrate-firestore":
        if repository is None:
            parser.error("Set SHELF_SENSE_DATA_BACKEND=firestore or FIRESTORE_EMULATOR_HOST before migration.")
        count = migrate_shop_to_firestore(
            database,
            settings.firestore_emulator_host,
            settings.google_cloud_project,
            args.shop_id,
            repository,
        )
        print(f"Migrated {count} document(s) for shop {args.shop_id}.")
    elif args.command == "verify-firestore":
        if repository is None:
            parser.error("Set SHELF_SENSE_DATA_BACKEND=firestore or FIRESTORE_EMULATOR_HOST before verification.")
        collections = (
            "products",
            "stockChecks",
            "stockCheckRequests",
            "cards",
            "decisions",
            "outcomes",
            "dailyKpis",
        )
        counts = {
            name: len(repository.list_documents(f"shops/{args.shop_id}/{name}"))
            for name in collections
        }
        print(json.dumps(counts, sort_keys=True))


if __name__ == "__main__":
    main()
