from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime
from typing import Any, Protocol

from .db import Database, PRODUCTS, hash_token, iso_now
from .firestore import FirestoreRepository


@dataclass
class AllowlistEntry:
    email: str
    shop_id: str
    shop_name: str
    active: bool = True
    is_synthetic: bool = False


@dataclass
class SessionRow:
    token_hash: str
    email: str
    shop_id: str
    created_at: str
    expires_at: str


class IdentityStore(Protocol):
    def get_allowlist(self, email: str) -> AllowlistEntry | None: ...
    def upsert_allowlist(self, entry: AllowlistEntry) -> None: ...
    def disable_allowlist(self, email: str) -> bool: ...
    def list_allowlist(self) -> list[AllowlistEntry]: ...
    def add_session(self, token: str, email: str, shop_id: str, expires_at: datetime) -> None: ...
    def get_session(self, token: str, now_iso: str) -> tuple[SessionRow, AllowlistEntry] | None: ...
    def delete_session(self, token: str) -> None: ...
    def delete_sessions_for_email(self, email: str) -> int: ...
    def seed_products(self, shop_id: str) -> None: ...
    def list_products(self, shop_id: str) -> list[dict[str, Any]]: ...


class SqliteIdentityStore:
    def __init__(self, database: Database) -> None:
        self.database = database

    def get_allowlist(self, email: str) -> AllowlistEntry | None:
        with self.database.connection() as connection:
            row = connection.execute(
                "SELECT email, shop_id, shop_name, active FROM allowlist WHERE email = ? COLLATE NOCASE",
                (email.lower(),),
            ).fetchone()
        if row is None:
            return None
        return AllowlistEntry(row["email"], row["shop_id"], row["shop_name"], bool(row["active"]))

    def upsert_allowlist(self, entry: AllowlistEntry) -> None:
        self.database.allowlist_user(entry.email, entry.shop_id, entry.shop_name)

    def disable_allowlist(self, email: str) -> bool:
        return self.database.disable_allowlisted_user(email)

    def list_allowlist(self) -> list[AllowlistEntry]:
        with self.database.connection() as connection:
            rows = connection.execute("SELECT email, shop_id, shop_name, active FROM allowlist ORDER BY email").fetchall()
        return [AllowlistEntry(row["email"], row["shop_id"], row["shop_name"], bool(row["active"])) for row in rows]

    def add_session(self, token: str, email: str, shop_id: str, expires_at: datetime) -> None:
        with self.database.transaction() as connection:
            Database.add_session(connection, token, email, shop_id, expires_at)

    def get_session(self, token: str, now_iso: str) -> tuple[SessionRow, AllowlistEntry] | None:
        digest = hash_token(token)
        with self.database.connection() as connection:
            row = connection.execute(
                """
                SELECT s.token_hash, s.email, s.shop_id, s.created_at, s.expires_at, a.shop_name, a.active
                FROM sessions AS s JOIN allowlist AS a ON a.email = s.email COLLATE NOCASE
                WHERE s.token_hash = ? AND s.expires_at > ? AND a.active = 1
                """,
                (digest, now_iso),
            ).fetchone()
        if row is None:
            return None
        session = SessionRow(row["token_hash"], row["email"], row["shop_id"], row["created_at"], row["expires_at"])
        allow = AllowlistEntry(row["email"], row["shop_id"], row["shop_name"], True)
        return session, allow

    def delete_session(self, token: str) -> None:
        with self.database.connection() as connection:
            connection.execute("DELETE FROM sessions WHERE token_hash = ?", (hash_token(token),))

    def delete_sessions_for_email(self, email: str) -> int:
        with self.database.connection() as connection:
            cursor = connection.execute("DELETE FROM sessions WHERE email = ? COLLATE NOCASE", (email.lower(),))
            return cursor.rowcount

    def seed_products(self, shop_id: str) -> None:
        with self.database.connection() as connection:
            for product in PRODUCTS:
                connection.execute(
                    """
                    INSERT OR IGNORE INTO products(
                        shop_id, id, name, unit, unit_plural, pack, unit_cost,
                        shelf_life_days, unit_weight_kg, image, typical_demand
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        shop_id,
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

    def list_products(self, shop_id: str) -> list[dict[str, Any]]:
        with self.database.connection() as connection:
            rows = connection.execute("SELECT * FROM products WHERE shop_id = ?", (shop_id,)).fetchall()
        return [dict(row) for row in rows]


class FirestoreIdentityStore:
    def __init__(self, repository: FirestoreRepository) -> None:
        self.repository = repository

    def get_allowlist(self, email: str) -> AllowlistEntry | None:
        document = self.repository.get_document(f"allowlist/{email.lower()}")
        if document is None:
            return None
        return AllowlistEntry(
            email=document.get("email", email.lower()),
            shop_id=document.get("shopId", ""),
            shop_name=document.get("shopName", ""),
            active=bool(document.get("active", True)),
            is_synthetic=bool(document.get("isSynthetic", False)),
        )

    def upsert_allowlist(self, entry: AllowlistEntry) -> None:
        self.repository.put_document(
            f"allowlist/{entry.email.lower()}",
            {
                "email": entry.email.lower(),
                "shopId": entry.shop_id,
                "shopName": entry.shop_name,
                "active": entry.active,
                "isSynthetic": entry.is_synthetic,
            },
        )
        self.seed_products(entry.shop_id)
        self.repository.put_document(
            f"shops/{entry.shop_id}",
            {"shopName": entry.shop_name, "isSynthetic": entry.is_synthetic, "updatedAt": iso_now()},
        )

    def disable_allowlist(self, email: str) -> bool:
        current = self.get_allowlist(email)
        if current is None:
            return False
        self.repository.patch_document(f"allowlist/{email.lower()}", {"active": False})
        self.delete_sessions_for_email(email)
        return True

    def list_allowlist(self) -> list[AllowlistEntry]:
        return [
            AllowlistEntry(
                email=row.get("email", row.get("id", "")),
                shop_id=row.get("shopId", ""),
                shop_name=row.get("shopName", ""),
                active=bool(row.get("active", True)),
                is_synthetic=bool(row.get("isSynthetic", False)),
            )
            for row in self.repository.list_documents("allowlist")
        ]

    def add_session(self, token: str, email: str, shop_id: str, expires_at: datetime) -> None:
        digest = hash_token(token)
        self.repository.put_document(
            f"sessions/{digest}",
            {
                "email": email.lower(),
                "shopId": shop_id,
                "createdAt": iso_now(),
                "expiresAt": expires_at.isoformat(),
            },
        )

    def get_session(self, token: str, now_iso: str) -> tuple[SessionRow, AllowlistEntry] | None:
        digest = hash_token(token)
        document = self.repository.get_document(f"sessions/{digest}")
        if document is None or document.get("expiresAt", "") <= now_iso:
            return None
        allow = self.get_allowlist(document.get("email", ""))
        if allow is None or not allow.active:
            return None
        session = SessionRow(digest, allow.email, allow.shop_id, document.get("createdAt", ""), document.get("expiresAt", ""))
        return session, allow

    def delete_session(self, token: str) -> None:
        self.repository.delete_document(f"sessions/{hash_token(token)}")

    def delete_sessions_for_email(self, email: str) -> int:
        removed = 0
        for row in self.repository.list_documents("sessions"):
            if row.get("email", "").lower() == email.lower():
                self.repository.delete_document(f"sessions/{row['id']}")
                removed += 1
        return removed

    def seed_products(self, shop_id: str) -> None:
        existing = {row.get("id") for row in self.repository.list_documents(f"shops/{shop_id}/products")}
        for product in PRODUCTS:
            if product["id"] in existing:
                continue
            self.repository.put_document(
                f"shops/{shop_id}/products/{product['id']}",
                {
                    "name": product["name"],
                    "unit": product["unit"],
                    "unitPlural": product["unitPlural"],
                    "pack": product["pack"],
                    "unitCost": product["unitCost"],
                    "shelfLifeDays": product["shelfLifeDays"],
                    "unitWeightKg": product["unitWeightKg"],
                    "image": product["image"],
                    "typicalDemand": product["typicalDemand"],
                },
            )

    def list_products(self, shop_id: str) -> list[dict[str, Any]]:
        return self.repository.list_documents(f"shops/{shop_id}/products")
