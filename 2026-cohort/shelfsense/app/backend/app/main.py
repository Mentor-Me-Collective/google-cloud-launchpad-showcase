from __future__ import annotations

import secrets
import sqlite3
from datetime import UTC, date, datetime, timedelta
from typing import Any

from fastapi import Depends, FastAPI, HTTPException, Query, Request, status
from fastapi.security import HTTPAuthorizationCredentials
from fastapi.middleware.cors import CORSMiddleware

from .auth import (
    GoogleTokenVerifier,
    Principal,
    _assert_local_auth_safe,
    bearer,
    get_principal,
    identity_from_app,
    login_with_google,
    login_with_local_email,
    register_local_shop,
    revoke_session,
)
from .config import Settings
from .db import Database, demo_history_records, hash_token, iso_now
from .domain import forecast_components, generate_card, score_outcome
from .emulators import mirror_document, publish_event, service_reachable
from .firestore import FirestoreRepository, MemoryFirestore
from .identity import AllowlistEntry, FirestoreIdentityStore, SqliteIdentityStore
from .nvidia import enrich_cards_with_reasons
from .pubsub import PubSubConsumer
from .schemas import (
    ActionCardResponse,
    AuthResponse,
    AuthenticatedUser,
    CardGenerationRequest,
    DecisionRequest,
    DecisionResponse,
    GoogleLoginRequest,
    LocalLoginRequest,
    LocalRegisterRequest,
    OutcomeRequest,
    OutcomeResponse,
    ProductResponse,
    SessionRevokeRequest,
    StockCheckRequest,
    StockCheckResponse,
)


def _dict(row: sqlite3.Row) -> dict[str, Any]:
    return dict(row)


def _card_response(row: sqlite3.Row) -> dict[str, Any]:
    return {
        "id": row["id"],
        "productId": row["product_id"],
        "date": row["card_date"],
        "action": row["action"],
        "quantity": row["quantity"],
        "discountPct": row["discount_pct"],
        "reason": row["reason"],
        "reasonSource": row["reason_source"],
        "confidence": row["confidence"],
        "expectedWasteIfNothing": row["expected_waste"],
        "forecast": row["forecast"],
        "unitsOnHand": row["units_on_hand"],
        "daysToExpiry": row["days_to_expiry"],
    }


def _query_sales(
    connection: sqlite3.Connection, shop_id: str, product_id: str, before: date
) -> list[tuple[date, int]]:
    rows = connection.execute(
        """
        SELECT c.card_date, o.units_sold
        FROM outcomes AS o
        JOIN cards AS c ON c.id = o.card_id
        WHERE o.shop_id = ? AND c.product_id = ? AND c.card_date < ?
          AND o.id = (
            SELECT latest.id FROM outcomes AS latest
            WHERE latest.shop_id = o.shop_id AND latest.card_id = o.card_id
            ORDER BY latest.recorded_at DESC, latest.id DESC LIMIT 1
          )
        ORDER BY c.card_date DESC
        LIMIT 28
        """,
        (shop_id, product_id, before.isoformat()),
    ).fetchall()
    return [(date.fromisoformat(row["card_date"]), row["units_sold"]) for row in rows]


def _seed_firestore_demo_shop(repository: FirestoreRepository, shop_id: str) -> None:
    shop_path = f"shops/{shop_id}"
    if (repository.get_document(shop_path) or {}).get("syntheticHistorySeeded"):
        return
    collection_names = {
        "stock": "stockChecks",
        "card": "cards",
        "decision": "decisions",
        "outcome": "outcomes",
    }
    existing_ids = {
        name: {document["id"] for document in repository.list_documents(f"{shop_path}/{name}")}
        for name in collection_names.values()
    }
    pending: list[tuple[str, dict[str, Any]]] = []
    for record in demo_history_records(shop_id, date.today()):
        for collection in ("stock", "card", "decision", "outcome"):
            item = record[collection]
            collection_name = collection_names[collection]
            if item["id"] in existing_ids[collection_name]:
                continue
            path = f"shops/{shop_id}/{collection_name}/{item['id']}"
            pending.append((path, {key: value for key, value in item.items() if key != "id"}))
    repository.create_documents(pending)
    repository.patch_document(shop_path, {"isSynthetic": True, "syntheticHistorySeeded": True})


def create_app(
    settings: Settings | None = None,
    database: Database | None = None,
    google_verifier: GoogleTokenVerifier | None = None,
    firestore: FirestoreRepository | None = None,
) -> FastAPI:
    selected_settings = settings or Settings.from_env()
    if selected_settings.data_backend not in {"sqlite", "firestore"}:
        raise ValueError("SHELF_SENSE_DATA_BACKEND must be 'sqlite' or 'firestore'.")
    _assert_local_auth_safe(selected_settings.local_auth, selected_settings.google_cloud_project)
    selected_database = database or Database(selected_settings.database_path)
    if selected_settings.data_backend != "firestore":
        selected_database.initialize()
    elif database is not None:
        selected_database.initialize()
    selected_firestore = firestore
    if selected_firestore is None and selected_settings.data_backend == "firestore":
        memory = MemoryFirestore() if selected_settings.firestore_emulator_host == "memory" else None
        selected_firestore = FirestoreRepository(
            selected_settings.firestore_emulator_host,
            selected_settings.google_cloud_project,
            memory=memory,
        )
    identity = (
        FirestoreIdentityStore(selected_firestore)
        if selected_settings.data_backend == "firestore" and selected_firestore is not None
        else SqliteIdentityStore(selected_database)
    )
    application = FastAPI(title="ShelfSense API", version="0.1.0")
    application.state.settings = selected_settings
    application.state.database = selected_database
    application.state.google_verifier = google_verifier
    application.state.firestore = selected_firestore
    application.state.identity = identity
    application.state.pubsub = PubSubConsumer(selected_settings.pubsub_emulator_host, selected_settings.google_cloud_project)
    application.state.nvidia_http_post = None
    application.add_middleware(
        CORSMiddleware,
        allow_origins=list(selected_settings.cors_allowed_origins),
        allow_credentials=False,
        allow_methods=["GET", "POST", "PUT", "DELETE", "OPTIONS"],
        allow_headers=["Authorization", "Content-Type"],
    )

    @application.get("/health")
    def health() -> dict[str, str]:
        return {"status": "ok"}

    @application.get("/health/services")
    def service_health() -> dict[str, Any]:
        firestore_healthy = service_reachable(selected_settings.firestore_emulator_host)
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            try:
                selected_firestore.list_page("_shelfsense_health", page_size=1)
                firestore_healthy = True
            except RuntimeError:
                firestore_healthy = False
        return {
            "backend": "ok",
            "timezone": selected_settings.timezone,
            "database": selected_settings.data_backend,
            "firestore": firestore_healthy,
            "pubsub": service_reachable(selected_settings.pubsub_emulator_host),
            "storage": (
                service_reachable(selected_settings.storage_endpoint)
                if selected_settings.storage_endpoint
                else selected_settings.storage_backend == "gcs"
            ),
        }

    @application.post("/auth/google", response_model=AuthResponse)
    def google_login(body: GoogleLoginRequest, request: Request) -> AuthResponse:
        verifier = request.app.state.google_verifier
        store = identity_from_app(request)
        if verifier is None:
            token, expires_at, user = login_with_google(body.id_token, selected_settings, store)
        else:
            token, expires_at, user = login_with_google(body.id_token, selected_settings, store, verifier)
        return AuthResponse(
            token=token,
            expires_at=expires_at.isoformat(),
            user=user.response(),
        )

    @application.post("/auth/local", response_model=AuthResponse)
    def local_login(body: LocalLoginRequest, request: Request) -> AuthResponse:
        token, expires_at, user = login_with_local_email(body.email, selected_settings, identity_from_app(request))
        return AuthResponse(token=token, expires_at=expires_at.isoformat(), user=user.response())

    @application.post("/auth/local/register", response_model=AuthResponse)
    def local_register(body: LocalRegisterRequest, request: Request) -> AuthResponse:
        token, expires_at, user = register_local_shop(body.email, body.shop_name, selected_settings, identity_from_app(request))
        return AuthResponse(token=token, expires_at=expires_at.isoformat(), user=user.response())

    @application.post("/auth/demo", response_model=AuthResponse)
    def demo_login(request: Request) -> AuthResponse:
        demo_email = "demo@shelfsense.app"
        demo_shop_id = "shop-demo"
        demo_shop_name = "ShelfSense Demo Shop"
        now = datetime.now(UTC).replace(microsecond=0)
        expires_at = now + timedelta(days=selected_settings.session_days)
        session_token = secrets.token_urlsafe(32)

        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            store = identity_from_app(request)
            entry = store.get_allowlist(demo_email)
            if entry is None:
                store.upsert_allowlist(AllowlistEntry(demo_email, demo_shop_id, demo_shop_name, True, is_synthetic=True))
            store.seed_products(demo_shop_id)
            _seed_firestore_demo_shop(selected_firestore, demo_shop_id)
            store.add_session(session_token, demo_email, demo_shop_id, expires_at)
            user = AuthenticatedUser(email=demo_email, shop_id=demo_shop_id, shop_name=demo_shop_name)
            return AuthResponse(token=session_token, expires_at=expires_at.isoformat(), user=user)

        # SQLite backend
        selected_database.allowlist_user(demo_email, demo_shop_id, demo_shop_name)
        selected_database.seed_demo_shop(demo_shop_id)
        store = identity_from_app(request)
        store.add_session(session_token, demo_email, demo_shop_id, expires_at)
        user = AuthenticatedUser(email=demo_email, shop_id=demo_shop_id, shop_name=demo_shop_name)
        return AuthResponse(token=session_token, expires_at=expires_at.isoformat(), user=user)

    @application.post("/auth/logout", status_code=status.HTTP_204_NO_CONTENT, response_model=None)
    def logout(
        request: Request,
        credentials: HTTPAuthorizationCredentials | None = Depends(bearer),
    ) -> None:
        if credentials is not None:
            revoke_session(request, credentials.credentials)

    @application.post("/auth/sessions/revoke")
    def revoke_sessions(
        body: SessionRevokeRequest,
        request: Request,
        principal: Principal = Depends(get_principal),
    ) -> dict[str, int]:
        email = (body.email or principal.email).strip().lower()
        if email != principal.email.lower():
            raise HTTPException(status_code=403, detail="You can only revoke sessions for your own account.")
        removed = identity_from_app(request).delete_sessions_for_email(email)
        return {"revoked": removed}

    @application.get("/admin/users")
    def list_users(request: Request, principal: Principal = Depends(get_principal)) -> list[dict[str, Any]]:
        return [
            {
                "email": entry.email,
                "shopId": entry.shop_id,
                "shopName": entry.shop_name,
                "active": entry.active,
                "isSynthetic": entry.is_synthetic,
            }
            for entry in identity_from_app(request).list_allowlist()
            if entry.shop_id == principal.shop_id
        ]

    @application.post("/admin/users/disable")
    def disable_user(
        body: SessionRevokeRequest,
        request: Request,
        principal: Principal = Depends(get_principal),
    ) -> dict[str, bool]:
        email = (body.email or principal.email).strip().lower()
        store = identity_from_app(request)
        entry = store.get_allowlist(email)
        if entry is None or entry.shop_id != principal.shop_id:
            raise HTTPException(status_code=404, detail="User not found in this shop.")
        return {"disabled": store.disable_allowlist(email)}

    @application.get("/products", response_model=list[ProductResponse])
    def get_products(principal: Principal = Depends(get_principal)) -> list[dict[str, Any]]:
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            documents = selected_firestore.list_documents(f"shops/{principal.shop_id}/products")
            return [
                {"id": row["id"], "name": row.get("name", ""), "unit": row.get("unit", "unit"), "unitPlural": row.get("unitPlural", row.get("unit", "units")), "pack": row.get("pack"), "unitCost": row.get("unitCost", 0), "shelfLifeDays": row.get("shelfLifeDays", 1), "unitWeightKg": row.get("unitWeightKg", 0), "image": row.get("image")}
                for row in documents
            ]
        with selected_database.connection() as connection:
            rows = connection.execute(
                """
                SELECT id, name, unit, unit_plural, pack, unit_cost,
                       shelf_life_days, unit_weight_kg, image
                FROM products WHERE shop_id = ? ORDER BY id
                """,
                (principal.shop_id,),
            ).fetchall()
        return [
            {
                "id": row["id"],
                "name": row["name"],
                "unit": row["unit"],
                "unitPlural": row["unit_plural"],
                "pack": row["pack"],
                "unitCost": row["unit_cost"],
                "shelfLifeDays": row["shelf_life_days"],
                "unitWeightKg": row["unit_weight_kg"],
                "image": row["image"],
            }
            for row in rows
        ]

    @application.put("/products/{product_id}", response_model=ProductResponse)
    def update_product(
        product_id: str, body: ProductResponse, principal: Principal = Depends(get_principal)
    ) -> dict[str, Any]:
        if body.id != product_id:
            raise HTTPException(status_code=422, detail="Product ID does not match the URL.")
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            products = repository.list_documents(f"shops/{principal.shop_id}/products")
            if not any(product.get("id") == product_id for product in products):
                raise HTTPException(status_code=404, detail="Product not found.")
            existing = next(product for product in products if product.get("id") == product_id)
            repository.patch_document(f"shops/{principal.shop_id}/products/{product_id}", {"unitCost": body.unit_cost})
            existing["unitCost"] = body.unit_cost
            return {"id": product_id, "name": existing.get("name", body.name), "unit": existing.get("unit", body.unit), "unitPlural": existing.get("unitPlural", body.unit_plural), "pack": existing.get("pack", body.pack), "unitCost": body.unit_cost, "shelfLifeDays": existing.get("shelfLifeDays", body.shelf_life_days), "unitWeightKg": existing.get("unitWeightKg", body.unit_weight_kg), "image": existing.get("image", body.image)}
        with selected_database.connection() as connection:
            cursor = connection.execute(
                "UPDATE products SET unit_cost = ? WHERE shop_id = ? AND id = ?",
                (body.unit_cost, principal.shop_id, product_id),
            )
            if cursor.rowcount == 0:
                raise HTTPException(status_code=404, detail="Product not found.")
            row = connection.execute(
                """
                SELECT id, name, unit, unit_plural, pack, unit_cost,
                       shelf_life_days, unit_weight_kg, image
                FROM products WHERE shop_id = ? AND id = ?
                """,
                (principal.shop_id, product_id),
            ).fetchone()
        return {
            "id": row["id"],
            "name": row["name"],
            "unit": row["unit"],
            "unitPlural": row["unit_plural"],
            "pack": row["pack"],
            "unitCost": row["unit_cost"],
            "shelfLifeDays": row["shelf_life_days"],
            "unitWeightKg": row["unit_weight_kg"],
            "image": row["image"],
        }

    @application.post("/stock-checks", response_model=StockCheckResponse)
    def post_stock_check(
        body: StockCheckRequest, principal: Principal = Depends(get_principal)
    ) -> dict[str, Any]:
        today = selected_settings.local_date()
        if body.expiry_date < today:
            raise HTTPException(status_code=422, detail="Expiry date cannot be in the past.")
        if body.expiry_date > today + timedelta(days=selected_settings.max_expiry_days):
            raise HTTPException(
                status_code=422,
                detail=f"Expiry date cannot be more than {selected_settings.max_expiry_days} days away.",
            )
        if body.check_date > today + timedelta(days=1):
            raise HTTPException(status_code=422, detail="Stock-check date cannot be in the future.")

        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            product_docs = repository.list_documents(f"shops/{principal.shop_id}/products")
            if not any(item.get("id") == body.product_id for item in product_docs):
                raise HTTPException(status_code=404, detail="Product not found.")
            stock_path = f"shops/{principal.shop_id}/stockChecks"
            replay = repository.get_document(
                f"shops/{principal.shop_id}/stockCheckRequests/{hash_token(body.request_id)}"
            )
            if replay:
                return {
                    "id": replay["stockCheckId"],
                    "requestId": replay["requestId"],
                    "productId": replay["productId"],
                    "units": replay["units"],
                    "expiryDate": replay["expiryDate"],
                    "date": replay["date"],
                    "labelReadBy": replay["labelReadBy"],
                    "checkedAt": replay["checkedAt"],
                }
            stock_docs = repository.list_documents(stock_path)
            current = next((item for item in stock_docs if item.get("productId") == body.product_id and item.get("date") == body.check_date.isoformat()), None)
            if current and body.base_checked_at and current.get("checkedAt") != body.base_checked_at:
                raise HTTPException(
                    status_code=409,
                    detail={
                        "conflict": True,
                        "message": "Another device updated this stock check while you were offline.",
                        "current": current,
                    },
                )
            check_id = current["id"] if current else f"sc-{secrets.token_urlsafe(12)}"
            response = {"id": check_id, "requestId": body.request_id, "productId": body.product_id, "units": body.units, "expiryDate": body.expiry_date.isoformat(), "date": body.check_date.isoformat(), "labelReadBy": body.label_read_by, "checkedAt": iso_now()}
            repository.put_document(f"{stock_path}/{check_id}", {key: value for key, value in response.items() if key != "id"})
            repository.put_document(
                f"shops/{principal.shop_id}/stockCheckRequests/{hash_token(body.request_id)}",
                {"stockCheckId": check_id, **{key: value for key, value in response.items() if key != "id"}},
            )
            publish_event(selected_settings.pubsub_emulator_host, selected_settings.google_cloud_project, "stock-checks", {"type": "stock_check.saved", "shopId": principal.shop_id, "productId": body.product_id, "date": body.check_date.isoformat()})
            return response

        with selected_database.transaction() as connection:
            replay = connection.execute(
                "SELECT response_json FROM stock_check_requests WHERE shop_id = ? AND request_id = ?",
                (principal.shop_id, body.request_id),
            ).fetchone()
            if replay is not None:
                return Database.json_load(replay["response_json"])
            product = connection.execute(
                "SELECT 1 FROM products WHERE shop_id = ? AND id = ?",
                (principal.shop_id, body.product_id),
            ).fetchone()
            if product is None:
                raise HTTPException(status_code=404, detail="Product not found.")
            # One owner check per product per day. A new submission replaces the
            # current value, while stock_check_requests keeps retries idempotent.
            current = connection.execute(
                """
                SELECT id, checked_at, request_id FROM stock_checks
                WHERE shop_id = ? AND product_id = ? AND check_date = ?
                ORDER BY checked_at DESC LIMIT 1
                """,
                (principal.shop_id, body.product_id, body.check_date.isoformat()),
            ).fetchone()
            if current is not None and body.base_checked_at and current["checked_at"] != body.base_checked_at:
                raise HTTPException(
                    status_code=409,
                    detail={
                        "conflict": True,
                        "message": "Another device updated this stock check while you were offline.",
                        "current": _stock_dict(current) if "product_id" in current.keys() else {
                            "id": current["id"],
                            "checkedAt": current["checked_at"],
                            "requestId": current["request_id"],
                        },
                    },
                )
            check_id = current["id"] if current is not None else f"sc-{secrets.token_urlsafe(12)}"
            checked_at = iso_now()
            if current is None:
                connection.execute(
                    """
                    INSERT INTO stock_checks(
                        id, request_id, shop_id, product_id, units, expiry_date,
                        check_date, label_read_by, checked_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (check_id, body.request_id, principal.shop_id, body.product_id, body.units,
                     body.expiry_date.isoformat(), body.check_date.isoformat(), body.label_read_by, checked_at),
                )
            else:
                connection.execute(
                    """
                    UPDATE stock_checks SET request_id = ?, units = ?, expiry_date = ?,
                        label_read_by = ?, checked_at = ? WHERE id = ?
                    """,
                    (body.request_id, body.units, body.expiry_date.isoformat(), body.label_read_by, checked_at, check_id),
                )
            response = {
                "id": check_id,
                "requestId": body.request_id,
                "productId": body.product_id,
                "units": body.units,
                "expiryDate": body.expiry_date.isoformat(),
                "date": body.check_date.isoformat(),
                "labelReadBy": body.label_read_by,
                "checkedAt": checked_at,
            }
            connection.execute(
                "INSERT INTO stock_check_requests(shop_id, request_id, response_json) VALUES (?, ?, ?)",
                (principal.shop_id, body.request_id, Database.json_dump(response)),
            )
        publish_event(
            selected_settings.pubsub_emulator_host,
            selected_settings.google_cloud_project,
            "stock-checks",
            {"type": "stock_check.saved", "shopId": principal.shop_id, "productId": body.product_id, "date": body.check_date.isoformat()},
        )
        mirror_document(
            selected_settings.firestore_emulator_host,
            selected_settings.google_cloud_project,
            f"shops/{principal.shop_id}/stockChecks/{check_id}",
            {"productId": body.product_id, "units": body.units, "expiryDate": body.expiry_date.isoformat(), "date": body.check_date.isoformat(), "checkedAt": checked_at},
        )
        return response

    @application.post("/cards/generate", response_model=list[ActionCardResponse])
    def generate_cards(
        body: CardGenerationRequest, principal: Principal = Depends(get_principal)
    ) -> list[dict[str, Any]]:
        card_date = body.date
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            products = repository.list_documents(f"shops/{principal.shop_id}/products")
            stock_docs = repository.list_documents(f"shops/{principal.shop_id}/stockChecks")
            outcome_docs = repository.list_documents(f"shops/{principal.shop_id}/outcomes")
            card_docs = repository.list_documents(f"shops/{principal.shop_id}/cards")
            cards: list[dict[str, Any]] = []
            for product in products:
                stocks = [item for item in stock_docs if item.get("productId") == product["id"] and item.get("date") == card_date.isoformat()]
                if not stocks:
                    continue
                stock = max(stocks, key=lambda item: item.get("checkedAt", ""))
                sales: list[tuple[date, int]] = []
                latest_by_card: dict[str, dict[str, Any]] = {}
                for outcome in outcome_docs:
                    card_id = str(outcome.get("cardId"))
                    current_outcome = latest_by_card.get(card_id)
                    if current_outcome is None or str(outcome.get("recordedAt", "")) >= str(current_outcome.get("recordedAt", "")):
                        latest_by_card[card_id] = outcome
                for outcome in latest_by_card.values():
                    linked = next((item for item in card_docs if item.get("id") == outcome.get("cardId")), None)
                    if linked and linked.get("productId") == product["id"] and linked.get("date", "") < card_date.isoformat() and outcome.get("unitsSold") is not None:
                        sales.append((date.fromisoformat(linked["date"]), int(outcome["unitsSold"])))
                card = generate_card(product, stock, sales, card_date)
                components = forecast_components(
                    float(product.get("typicalDemand") or product.get("typical_demand") or 0),
                    str(product.get("image") or "milk"),
                    card_date,
                    sales,
                )
                card["id"] = f'{principal.shop_id}-{card["id"]}'
                repository.put_document(
                    f"shops/{principal.shop_id}/forecastHistory/{card_date.isoformat()}_{product['id']}",
                    {**components, "productId": product["id"], "date": card_date.isoformat(), "cardId": card["id"]},
                )
                cards.append(card)
            products_by_id = {str(item.get("id")): item for item in products}
            enrich_cards_with_reasons(
                cards=cards,
                products_by_id=products_by_id,
                user_email=principal.email,
                shop_id=principal.shop_id,
                card_date=card_date,
                settings=application.state.settings,
                firestore=repository,
                http_post=application.state.nvidia_http_post,
                session_id=principal.session_id,
            )
            for card in cards:
                repository.put_document(
                    f"shops/{principal.shop_id}/cards/{card['id']}",
                    {key: value for key, value in card.items() if key != "id"},
                )
            publish_event(selected_settings.pubsub_emulator_host, selected_settings.google_cloud_project, "cards", {"type": "cards.generated", "shopId": principal.shop_id, "date": card_date.isoformat(), "count": len(cards)})
            application.state.pubsub.consume("cards", lambda payload: repository.put_document(
                f"shops/{principal.shop_id}/eventLog/{payload.get('type', 'cards')}-{card_date.isoformat()}",
                payload,
            ))
            return cards
        with selected_database.transaction() as connection:
            products = connection.execute(
                "SELECT * FROM products WHERE shop_id = ? ORDER BY id",
                (principal.shop_id,),
            ).fetchall()
            cards: list[dict[str, Any]] = []
            for product in products:
                stock = connection.execute(
                    """
                    SELECT * FROM stock_checks
                    WHERE shop_id = ? AND product_id = ? AND check_date = ?
                    ORDER BY checked_at DESC LIMIT 1
                    """,
                    (principal.shop_id, product["id"], card_date.isoformat()),
                ).fetchone()
                if stock is None:
                    continue
                sales = _query_sales(connection, principal.shop_id, product["id"], card_date)
                card = generate_card(product, stock, sales, card_date)
                card["id"] = f'{principal.shop_id}-{card["id"]}'
                connection.execute(
                    """
                    INSERT INTO cards(
                        id, shop_id, product_id, card_date, action, quantity,
                        discount_pct, reason, reason_source, confidence, expected_waste,
                        forecast, units_on_hand, days_to_expiry, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(shop_id, product_id, card_date) DO UPDATE SET
                        action = excluded.action,
                        quantity = excluded.quantity,
                        discount_pct = excluded.discount_pct,
                        reason = excluded.reason,
                        reason_source = excluded.reason_source,
                        confidence = excluded.confidence,
                        expected_waste = excluded.expected_waste,
                        forecast = excluded.forecast,
                        units_on_hand = excluded.units_on_hand,
                        days_to_expiry = excluded.days_to_expiry,
                        created_at = excluded.created_at
                    """,
                    (
                        card["id"],
                        principal.shop_id,
                        product["id"],
                        card_date.isoformat(),
                        card["action"],
                        card.get("quantity"),
                        card.get("discountPct"),
                        card["reason"],
                        card.get("reasonSource", "template"),
                        card["confidence"],
                        card["expectedWasteIfNothing"],
                        card["forecast"],
                        card["unitsOnHand"],
                        card["daysToExpiry"],
                        iso_now(),
                    ),
                )
                cards.append(card)
            products_by_id = {str(item["id"]): dict(item) for item in products}
        enrich_cards_with_reasons(
            cards=cards,
            products_by_id=products_by_id,
            user_email=principal.email,
            shop_id=principal.shop_id,
            card_date=card_date,
            settings=application.state.settings,
            database=selected_database,
            http_post=application.state.nvidia_http_post,
            session_id=principal.session_id,
        )
        with selected_database.transaction() as connection:
            for card in cards:
                connection.execute(
                    """
                    UPDATE cards SET reason = ?, reason_source = ?
                    WHERE shop_id = ? AND product_id = ? AND card_date = ?
                    """,
                    (
                        card["reason"],
                        card.get("reasonSource", "template"),
                        principal.shop_id,
                        card["productId"],
                        card_date.isoformat(),
                    ),
                )
        for card in cards:
            mirror_document(
                selected_settings.firestore_emulator_host,
                selected_settings.google_cloud_project,
                f"shops/{principal.shop_id}/cards/{card['id']}",
                {"productId": card["productId"], "date": card["date"], "action": card["action"], "quantity": card.get("quantity"), "discountPct": card.get("discountPct"), "reason": card["reason"], "reasonSource": card.get("reasonSource", "template"), "confidence": card["confidence"], "expectedWasteIfNothing": card["expectedWasteIfNothing"], "forecast": card["forecast"], "unitsOnHand": card["unitsOnHand"], "daysToExpiry": card["daysToExpiry"]},
            )
        return cards

    @application.post("/decisions", response_model=DecisionResponse)
    def post_decision(
        body: DecisionRequest, principal: Principal = Depends(get_principal)
    ) -> dict[str, Any]:
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            decision_path = f"shops/{principal.shop_id}/decisions"
            existing = next((item for item in repository.list_documents(decision_path) if item.get("requestId") == body.request_id), None)
            if existing:
                return {"id": existing["id"], "requestId": existing["requestId"], "actorEmail": existing.get("actorEmail", ""), "cardId": existing["cardId"], "revision": existing["revision"], "decision": existing["decision"], "editedQuantity": existing.get("editedQuantity"), "editedAction": existing.get("editedAction"), "originalCard": existing.get("originalCard", {}), "finalCard": existing.get("finalCard", {}), "decidedAt": existing["decidedAt"]}
            card = next((item for item in repository.list_documents(f"shops/{principal.shop_id}/cards") if item.get("id") == body.card_id), None)
            if card is None:
                raise HTTPException(status_code=404, detail="Card not found.")
            original = {"id": body.card_id, "productId": card.get("productId"), "date": card.get("date"), "action": card.get("action"), "quantity": card.get("quantity"), "discountPct": card.get("discountPct"), "reason": card.get("reason"), "confidence": card.get("confidence"), "expectedWasteIfNothing": card.get("expectedWasteIfNothing", 0), "forecast": card.get("forecast", 0), "unitsOnHand": card.get("unitsOnHand", 0), "daysToExpiry": card.get("daysToExpiry", 0)}
            final = dict(original)
            if body.decision == "edit":
                if body.edited_action is None:
                    raise HTTPException(status_code=422, detail="An edited action is required.")
                if body.edited_action == "ORDER" and body.edited_quantity is None:
                    raise HTTPException(status_code=422, detail="An order quantity is required.")
                if body.edited_action == "DISCOUNT" and (body.edited_quantity is None or body.edited_quantity > 100):
                    raise HTTPException(status_code=422, detail="Discount must be between 0 and 100.")
                final["action"] = body.edited_action
                final["quantity"] = body.edited_quantity if body.edited_action == "ORDER" else None
                final["discountPct"] = body.edited_quantity if body.edited_action == "DISCOUNT" else None
            decisions = [item for item in repository.list_documents(decision_path) if item.get("cardId") == body.card_id]
            decision_id = f"d-{secrets.token_urlsafe(12)}"
            record = {"requestId": body.request_id, "actorEmail": principal.email, "cardId": body.card_id, "revision": max([int(item.get("revision", 0)) for item in decisions], default=0) + 1, "decision": body.decision, "editedQuantity": body.edited_quantity, "editedAction": body.edited_action, "originalCard": original, "finalCard": final, "decidedAt": iso_now()}
            repository.put_document(f"{decision_path}/{decision_id}", record)
            return {"id": decision_id, **record, "originalCard": original, "finalCard": final}
        with selected_database.transaction() as connection:
            existing = connection.execute(
                "SELECT * FROM decisions WHERE shop_id = ? AND request_id = ?",
                (principal.shop_id, body.request_id),
            ).fetchone()
            if existing is not None:
                return _decision_dict(existing)
            card_row = connection.execute(
                "SELECT * FROM cards WHERE shop_id = ? AND id = ?",
                (principal.shop_id, body.card_id),
            ).fetchone()
            if card_row is None:
                raise HTTPException(status_code=404, detail="Card not found.")
            original = _card_response(card_row)
            final = dict(original)
            if body.decision == "edit":
                if body.edited_action is None:
                    raise HTTPException(status_code=422, detail="An edited action is required.")
                final["action"] = body.edited_action
                if body.edited_action == "ORDER":
                    if body.edited_quantity is None:
                        raise HTTPException(status_code=422, detail="An order quantity is required.")
                    final["quantity"] = body.edited_quantity
                    final["discountPct"] = None
                elif body.edited_action == "DISCOUNT":
                    if body.edited_quantity is None or body.edited_quantity > 100:
                        raise HTTPException(status_code=422, detail="Discount must be between 0 and 100.")
                    final["discountPct"] = body.edited_quantity
                    final["quantity"] = None
                else:
                    final["quantity"] = None
                    final["discountPct"] = None
            latest = connection.execute(
                "SELECT COALESCE(MAX(revision), 0) AS revision FROM decisions WHERE shop_id = ? AND card_id = ?",
                (principal.shop_id, body.card_id),
            ).fetchone()
            revision = latest["revision"] + 1
            decision_id = f"d-{secrets.token_urlsafe(12)}"
            decided_at = iso_now()
            connection.execute(
                """
                INSERT INTO decisions(
                    id, request_id, shop_id, actor_email, card_id, revision, decision,
                    edited_quantity, edited_action, original_card_json,
                    final_card_json, decided_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    decision_id,
                    body.request_id,
                    principal.shop_id,
                    principal.email,
                    body.card_id,
                    revision,
                    body.decision,
                    body.edited_quantity,
                    body.edited_action,
                    Database.json_dump(original),
                    Database.json_dump(final),
                    decided_at,
                ),
            )
            saved = connection.execute("SELECT * FROM decisions WHERE id = ?", (decision_id,)).fetchone()
        decision_response = _decision_dict(saved)
        mirror_document(
            selected_settings.firestore_emulator_host,
            selected_settings.google_cloud_project,
            f"shops/{principal.shop_id}/decisions/{decision_id}",
            {"requestId": decision_response["requestId"], "cardId": body.card_id, "decision": body.decision, "actorEmail": principal.email, "revision": decision_response["revision"], "editedQuantity": decision_response["editedQuantity"], "editedAction": decision_response["editedAction"], "originalCard": decision_response["originalCard"], "finalCard": decision_response["finalCard"], "decidedAt": decision_response["decidedAt"]},
        )
        return decision_response

    @application.post("/outcomes", response_model=OutcomeResponse)
    def post_outcome(
        body: OutcomeRequest, principal: Principal = Depends(get_principal)
    ) -> dict[str, Any]:
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            outcome_path = f"shops/{principal.shop_id}/outcomes"
            existing = next((item for item in repository.list_documents(outcome_path) if item.get("requestId") == body.request_id), None)
            if existing:
                return {"id": existing["id"], "requestId": existing["requestId"], "cardId": existing["cardId"], "soldOut": existing.get("soldOut"), "unitsSold": existing.get("unitsSold"), "unitsWasted": existing.get("unitsWasted"), "rating": existing.get("rating"), "recordedAt": existing["recordedAt"]}
            card = next((item for item in repository.list_documents(f"shops/{principal.shop_id}/cards") if item.get("id") == body.card_id), None)
            if card is None:
                raise HTTPException(status_code=404, detail="Card not found.")
            rating = score_outcome(body.sold_out, body.units_wasted, card.get("expectedWasteIfNothing"))
            outcome_id = f"o-{secrets.token_urlsafe(12)}"
            recorded_at = iso_now()
            record = {"requestId": body.request_id, "cardId": body.card_id, "soldOut": body.sold_out, "unitsSold": body.units_sold, "unitsWasted": body.units_wasted, "rating": rating, "recordedAt": recorded_at}
            repository.put_document(f"{outcome_path}/{outcome_id}", record)
            publish_event(selected_settings.pubsub_emulator_host, selected_settings.google_cloud_project, "outcomes", {"type": "outcome.saved", "shopId": principal.shop_id, "cardId": body.card_id, "rating": rating})
            return {"id": outcome_id, **record}
        with selected_database.transaction() as connection:
            existing = connection.execute(
                "SELECT * FROM outcomes WHERE shop_id = ? AND request_id = ?",
                (principal.shop_id, body.request_id),
            ).fetchone()
            if existing is not None:
                return _outcome_dict(existing)
            card = connection.execute(
                "SELECT * FROM cards WHERE shop_id = ? AND id = ?",
                (principal.shop_id, body.card_id),
            ).fetchone()
            if card is None:
                raise HTTPException(status_code=404, detail="Card not found.")
            rating = score_outcome(
                body.sold_out, body.units_wasted, card["expected_waste"]
            )
            outcome_id = f"o-{secrets.token_urlsafe(12)}"
            recorded_at = iso_now()
            connection.execute(
                """
                INSERT INTO outcomes(
                    id, request_id, shop_id, card_id, sold_out, units_sold,
                    units_wasted, rating, recorded_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    outcome_id,
                    body.request_id,
                    principal.shop_id,
                    body.card_id,
                    None if body.sold_out is None else int(body.sold_out),
                    body.units_sold,
                    body.units_wasted,
                    rating,
                    recorded_at,
                ),
            )
            saved = connection.execute("SELECT * FROM outcomes WHERE id = ?", (outcome_id,)).fetchone()
        publish_event(
            selected_settings.pubsub_emulator_host,
            selected_settings.google_cloud_project,
            "outcomes",
            {"type": "outcome.saved", "shopId": principal.shop_id, "cardId": body.card_id, "rating": rating},
        )
        mirror_document(
            selected_settings.firestore_emulator_host,
            selected_settings.google_cloud_project,
            f"shops/{principal.shop_id}/outcomes/{outcome_id}",
            {"requestId": body.request_id, "cardId": body.card_id, "rating": rating, "soldOut": body.sold_out, "unitsSold": body.units_sold, "unitsWasted": body.units_wasted, "recordedAt": recorded_at},
        )
        return _outcome_dict(saved)

    @application.get("/snapshot")
    def get_snapshot(principal: Principal = Depends(get_principal)) -> dict[str, Any]:
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            products = get_products(principal)
            stock = repository.list_documents(f"shops/{principal.shop_id}/stockChecks")
            cards = repository.list_documents(f"shops/{principal.shop_id}/cards")
            decisions = repository.list_documents(f"shops/{principal.shop_id}/decisions")
            outcomes = repository.list_documents(f"shops/{principal.shop_id}/outcomes")
            return {
                "products": products,
                "stockChecks": stock,
                "cards": [{**card, "expectedWasteIfNothing": card.get("expectedWasteIfNothing", 0)} for card in cards],
                "decisions": [{**decision, "originalCard": decision.get("originalCard", {}), "finalCard": decision.get("finalCard", {})} for decision in decisions],
                "outcomes": outcomes,
            }
        with selected_database.connection() as connection:
            stock = connection.execute(
                """
                SELECT current.* FROM stock_checks AS current
                WHERE current.shop_id = ? AND current.id = (
                    SELECT latest.id FROM stock_checks AS latest
                    WHERE latest.shop_id = current.shop_id
                      AND latest.product_id = current.product_id
                      AND latest.check_date = current.check_date
                    ORDER BY latest.checked_at DESC, latest.id DESC LIMIT 1
                )
                ORDER BY current.checked_at
                """,
                (principal.shop_id,),
            ).fetchall()
            cards = connection.execute(
                "SELECT * FROM cards WHERE shop_id = ? ORDER BY card_date",
                (principal.shop_id,),
            ).fetchall()
            decisions = connection.execute(
                "SELECT * FROM decisions WHERE shop_id = ? ORDER BY decided_at, revision",
                (principal.shop_id,),
            ).fetchall()
            outcomes = connection.execute(
                "SELECT * FROM outcomes WHERE shop_id = ? ORDER BY recorded_at",
                (principal.shop_id,),
            ).fetchall()
        return {
            "products": get_products(principal),
            "stockChecks": [_stock_dict(row) for row in stock],
            "cards": [_card_response(row) for row in cards],
            "decisions": [_decision_dict(row) for row in decisions],
            "outcomes": [_outcome_dict(row) for row in outcomes],
        }

    @application.get("/decisions")
    def get_decisions(principal: Principal = Depends(get_principal)) -> list[dict[str, Any]]:
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            rows = selected_firestore.list_documents(f"shops/{principal.shop_id}/decisions")
            rows.sort(key=lambda item: (item.get("decidedAt", ""), int(item.get("revision", 0))))
            return [{"id": row["id"], "requestId": row.get("requestId", ""), "actorEmail": row.get("actorEmail", ""), "cardId": row.get("cardId", ""), "revision": row.get("revision", 1), "decision": row.get("decision", "approve"), "editedQuantity": row.get("editedQuantity"), "editedAction": row.get("editedAction"), "originalCard": row.get("originalCard", {}), "finalCard": row.get("finalCard", {}), "decidedAt": row.get("decidedAt", "")} for row in rows]
        with selected_database.connection() as connection:
            rows = connection.execute(
                "SELECT * FROM decisions WHERE shop_id = ? ORDER BY decided_at, revision",
                (principal.shop_id,),
            ).fetchall()
        return [_decision_dict(row) for row in rows]

    @application.get("/metrics")
    def get_metrics(
        from_date: date = Query(alias="from"),
        to_date: date = Query(alias="to"),
        principal: Principal = Depends(get_principal),
    ) -> dict[str, Any]:
        if to_date < from_date:
            raise HTTPException(status_code=422, detail="to must be on or after from.")
        if (to_date - from_date).days > 366:
            raise HTTPException(status_code=422, detail="Date range cannot exceed 367 days.")
        decisions_by_card: dict[str, str] = {}
        provenance = "synthetic" if principal.shop_id == "shop-demo" else "observed"
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            repository = selected_firestore
            card_docs = [row for row in repository.list_documents(f"shops/{principal.shop_id}/cards") if from_date.isoformat() <= row.get("date", "") <= to_date.isoformat()]
            product_docs = {row["id"]: row for row in repository.list_documents(f"shops/{principal.shop_id}/products")}
            outcome_docs = repository.list_documents(f"shops/{principal.shop_id}/outcomes")
            shop_meta = repository.get_document(f"shops/{principal.shop_id}") or {}
            if shop_meta.get("isSynthetic"):
                provenance = "synthetic"
            for decision in repository.list_documents(f"shops/{principal.shop_id}/decisions"):
                card_id = str(decision.get("cardId"))
                current = decisions_by_card.get(card_id)
                if current is None or int(decision.get("revision", 0)) >= 0:
                    decisions_by_card[card_id] = str(decision.get("decision"))
            rows = []
            for card in card_docs:
                product = product_docs.get(card.get("productId"), {})
                outcomes = [row for row in outcome_docs if row.get("cardId") == card.get("id")]
                outcome = max(outcomes, key=lambda item: item.get("recordedAt", ""), default={})
                rows.append({"card_date": card.get("date"), "product_id": card.get("productId"), "expected_waste": card.get("expectedWasteIfNothing", 0), "forecast": card.get("forecast", 0), "units_on_hand": card.get("unitsOnHand", 0), "unit_cost": product.get("unitCost", 0), "unit_weight_kg": product.get("unitWeightKg", 0), "units_wasted": outcome.get("unitsWasted"), "sold_out": outcome.get("soldOut"), "rating": outcome.get("rating")})
        else:
            with selected_database.connection() as connection:
                rows = connection.execute(
                    """
                    SELECT c.card_date, c.product_id, c.expected_waste,
                           c.forecast, c.units_on_hand, p.unit_cost,
                           p.unit_weight_kg, o.units_wasted, o.sold_out, o.rating
                    FROM cards c
                    JOIN products p ON p.shop_id = c.shop_id AND p.id = c.product_id
                    LEFT JOIN outcomes o ON o.card_id = c.id AND o.shop_id = c.shop_id
                      AND o.id = (
                        SELECT latest.id FROM outcomes AS latest
                        WHERE latest.shop_id = c.shop_id AND latest.card_id = c.id
                        ORDER BY latest.recorded_at DESC, latest.id DESC LIMIT 1
                      )
                    WHERE c.shop_id = ? AND c.card_date BETWEEN ? AND ?
                    ORDER BY c.card_date, c.product_id
                    """,
                    (principal.shop_id, from_date.isoformat(), to_date.isoformat()),
                ).fetchall()
                decision_rows = connection.execute(
                    """
                    SELECT card_id, decision, revision FROM decisions
                    WHERE shop_id = ? ORDER BY revision
                    """,
                    (principal.shop_id,),
                ).fetchall()
                for decision in decision_rows:
                    decisions_by_card[decision["card_id"]] = decision["decision"]
        per_day: dict[str, dict[str, Any]] = {}
        product_sums: dict[str, dict[str, float]] = {}
        for row in rows:
            day = per_day.setdefault(
                row["card_date"],
                {
                    "date": row["card_date"],
                    "unitsWasted": 0,
                    "baselineUnitsWasted": 0,
                    "kgSaved": 0.0,
                    "moneySaved": 0.0,
                    "stockouts": 0,
                    "accuracyPct": None,
                    "_rated": 0,
                    "_right": 0,
                },
            )
            if row["units_wasted"] is None:
                continue
            saved = row["expected_waste"] - row["units_wasted"]
            day["unitsWasted"] += row["units_wasted"]
            day["baselineUnitsWasted"] += row["expected_waste"]
            day["kgSaved"] += saved * row["unit_weight_kg"]
            day["moneySaved"] += saved * row["unit_cost"]
            day["stockouts"] += int(bool(row["sold_out"]))
            day["_rated"] += 1
            day["_right"] += int(row["rating"] == "right")
            product = product_sums.setdefault(row["product_id"], {"kgSaved": 0.0, "unitsSaved": 0.0})
            product["kgSaved"] += saved * row["unit_weight_kg"]
            product["unitsSaved"] += saved
        days = []
        for day in per_day.values():
            rated = day.pop("_rated")
            right = day.pop("_right")
            day["accuracyPct"] = round(100 * right / rated) if rated else None
            day["kgSaved"] = round(day["kgSaved"], 1)
            day["moneySaved"] = round(day["moneySaved"])
            day["baselineUnitsWasted"] = round(day["baselineUnitsWasted"], 1)
            days.append(day)
        totals = {
            "unitsWasted": sum(day["unitsWasted"] for day in days),
            "baselineUnitsWasted": round(sum(day["baselineUnitsWasted"] for day in days)),
            "stockouts": sum(day["stockouts"] for day in days),
            "moneySaved": round(sum(day["moneySaved"] for day in days)),
            "kgSaved": round(sum(day["kgSaved"] for day in days), 1),
            "accuracyPct": None,
        }
        total_rated = sum(
            1 for row in rows if row["rating"] is not None
        )
        total_right = sum(1 for row in rows if row["rating"] == "right")
        totals["accuracyPct"] = round(100 * total_right / total_rated) if total_rated else None
        decided = len(decisions_by_card)
        approved = sum(1 for value in decisions_by_card.values() if value == "approve")
        totals["approvalRatePct"] = round(100 * approved / decided) if decided else None
        return {
            "from": from_date.isoformat(),
            "to": to_date.isoformat(),
            "provenance": provenance,
            "baseline": "naive_expected_waste_if_nothing",
            "days": days,
            "totals": totals,
            "byProduct": [
                {
                    "productId": product_id,
                    "kgSaved": round(values["kgSaved"], 1),
                    "unitsSaved": round(values["unitsSaved"]),
                }
                for product_id, values in product_sums.items()
            ],
        }

    @application.get("/history")
    def get_history(principal: Principal = Depends(get_principal)) -> dict[str, Any]:
        return get_snapshot(principal)

    @application.get("/stock-checks")
    def get_stock_checks(
        principal: Principal = Depends(get_principal),
        page_size: int = Query(default=100, ge=1, le=300),
        page_token: str | None = None,
    ) -> dict[str, Any]:
        if selected_settings.data_backend == "firestore" and selected_firestore is not None:
            rows, token = selected_firestore.list_page(
                f"shops/{principal.shop_id}/stockChecks", page_size=page_size, page_token=page_token
            )
            return {"items": rows, "nextPageToken": token}
        with selected_database.connection() as connection:
            rows = connection.execute(
                "SELECT * FROM stock_checks WHERE shop_id = ? ORDER BY checked_at LIMIT ? OFFSET ?",
                (principal.shop_id, page_size, int(page_token or 0)),
            ).fetchall()
        items = [_stock_dict(row) for row in rows]
        next_token = str(int(page_token or 0) + page_size) if len(items) == page_size else None
        return {"items": items, "nextPageToken": next_token}

    @application.post("/events/consume")
    def consume_events(principal: Principal = Depends(get_principal)) -> dict[str, Any]:
        consumer: PubSubConsumer = application.state.pubsub
        results = {}
        for topic in ("stock-checks", "cards", "outcomes", "forecasts"):
            results[topic] = consumer.consume(
                topic,
                lambda payload, current_topic=topic: (
                    selected_firestore.put_document(
                        f"shops/{principal.shop_id}/eventLog/{current_topic}-{payload.get('type', 'event')}-{iso_now()}",
                        payload,
                    )
                    if selected_firestore is not None
                    else None
                ),
            )
        return results

    return application


def _stock_dict(row: sqlite3.Row) -> dict[str, Any]:
    return {
        "id": row["id"],
        "requestId": row["request_id"],
        "productId": row["product_id"],
        "units": row["units"],
        "expiryDate": row["expiry_date"],
        "date": row["check_date"],
        "labelReadBy": row["label_read_by"],
        "checkedAt": row["checked_at"],
    }


def _decision_dict(row: sqlite3.Row) -> dict[str, Any]:
    return {
        "id": row["id"],
        "requestId": row["request_id"],
        "actorEmail": row["actor_email"],
        "cardId": row["card_id"],
        "revision": row["revision"],
        "decision": row["decision"],
        "editedQuantity": row["edited_quantity"],
        "editedAction": row["edited_action"],
        "originalCard": Database.json_load(row["original_card_json"]),
        "finalCard": Database.json_load(row["final_card_json"]),
        "decidedAt": row["decided_at"],
    }


def _outcome_dict(row: sqlite3.Row) -> dict[str, Any]:
    return {
        "id": row["id"],
        "requestId": row["request_id"],
        "cardId": row["card_id"],
        "soldOut": None if row["sold_out"] is None else bool(row["sold_out"]),
        "unitsSold": row["units_sold"],
        "unitsWasted": row["units_wasted"],
        "rating": row["rating"],
        "recordedAt": row["recorded_at"],
    }


app = create_app()
