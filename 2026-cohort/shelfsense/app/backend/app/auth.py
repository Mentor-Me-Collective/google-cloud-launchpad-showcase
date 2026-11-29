from __future__ import annotations

import secrets
import hashlib
import re
import sqlite3
from dataclasses import dataclass
from datetime import UTC, datetime, timedelta
from typing import Any, Callable

from fastapi import Depends, HTTPException, Request, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from .config import Settings
from .db import Database
from .identity import AllowlistEntry, IdentityStore, SqliteIdentityStore
from .schemas import AuthenticatedUser

bearer = HTTPBearer(auto_error=False)

# Project ID prefixes/substrings that indicate a safe local/demo environment.
_LOCAL_PROJECT_PATTERNS = {"local", "demo", "test", "emulator", "dev"}


def _assert_local_auth_safe(local_auth: bool, project: str) -> None:
    """Raise ValueError if LOCAL_AUTH is enabled against a production project.

    Local authentication bypasses all identity verification and must never be
    enabled in a production environment. This guard checks the Google Cloud
    project ID for well-known local/demo patterns and rejects anything that
    looks like a real project.
    """
    if not local_auth:
        return
    project_lower = project.lower()
    if any(pattern in project_lower for pattern in _LOCAL_PROJECT_PATTERNS):
        return
    raise ValueError(
        f"LOCAL_AUTH is enabled but GOOGLE_CLOUD_PROJECT='{project}' does not look like a "
        "local or demo project. Disable LOCAL_AUTH (SHELF_SENSE_LOCAL_AUTH=false) before "
        "deploying to a production environment."
    )


@dataclass(frozen=True)
class Identity:
    email: str
    email_verified: bool


@dataclass(frozen=True)
class Principal:
    email: str
    shop_id: str
    shop_name: str
    expires_at: datetime
    session_id: str = ""

    def response(self) -> AuthenticatedUser:
        return AuthenticatedUser(email=self.email, shop_id=self.shop_id, shop_name=self.shop_name)


GoogleTokenVerifier = Callable[[str, str], Identity]


def verify_google_token(id_token: str, client_id: str) -> Identity:
    try:
        from google.auth.exceptions import GoogleAuthError
        from google.auth.transport.requests import Request as GoogleRequest
        from google.oauth2 import id_token as google_id_token

        payload: dict[str, Any] = google_id_token.verify_oauth2_token(
            id_token,
            GoogleRequest(),
            audience=client_id,
        )
    except (ValueError, GoogleAuthError) as error:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Google sign-in token is invalid or expired.",
        ) from error
    email = payload.get("email")
    if not isinstance(email, str) or not payload.get("email_verified", False):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="A verified Google email is required.",
        )
    return Identity(email=email.lower(), email_verified=True)


def identity_from_app(request: Request) -> IdentityStore:
    store = getattr(request.app.state, "identity", None)
    if store is not None:
        return store
    return SqliteIdentityStore(request.app.state.database)


def login_with_google(
    token: str,
    settings: Settings,
    store: IdentityStore,
    verifier: GoogleTokenVerifier = verify_google_token,
) -> tuple[str, datetime, Principal]:
    client_ids = settings.google_client_ids or (
        (settings.google_client_id,) if settings.google_client_id else ()
    )
    if not client_ids:
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail="Google sign-in is not configured on this server.",
        )
    google_identity = None
    for client_id in client_ids:
        try:
            google_identity = verifier(token, client_id)
            break
        except HTTPException as error:
            if error.status_code != status.HTTP_401_UNAUTHORIZED:
                raise
        except ValueError:
            continue
    if google_identity is None:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Google sign-in token is invalid or expired.",
        )
    if not google_identity.email_verified:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="A verified Google email is required.")

    row = store.get_allowlist(google_identity.email.lower())
    if row is None or not row.active:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="This Google account is not authorized.")

    now = datetime.now(UTC).replace(microsecond=0)
    expires_at = now + timedelta(days=settings.session_days)
    session_token = secrets.token_urlsafe(32)
    store.add_session(session_token, row.email, row.shop_id, expires_at)
    return (
        session_token,
        expires_at,
        Principal(row.email, row.shop_id, row.shop_name, expires_at),
    )


def login_with_local_email(
    email: str, settings: Settings, identity: IdentityStore
) -> tuple[str, datetime, Principal]:
    """Development-only login. It is never enabled unless explicitly opted in."""
    if not settings.local_auth:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Local sign-in is disabled.")
    normalized = email.strip().lower()
    if "@" not in normalized or len(normalized) > 320:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="A valid local email is required.")
    now = datetime.now(UTC).replace(microsecond=0)
    expires_at = now + timedelta(days=settings.session_days)
    session_token = secrets.token_urlsafe(32)
    row = identity.get_allowlist(normalized)
    if row is None or not row.active:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="This local email is not authorized.")
    identity.add_session(session_token, row.email, row.shop_id, expires_at)
    return session_token, expires_at, Principal(row.email, row.shop_id, row.shop_name, expires_at)


def register_local_shop(
    email: str, shop_name: str, settings: Settings, identity: IdentityStore
) -> tuple[str, datetime, Principal]:
    if not settings.local_auth:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Local sign-in is disabled.")
    normalized = email.strip().lower()
    name = shop_name.strip()
    if "@" not in normalized or len(normalized) > 320:
        raise HTTPException(status_code=422, detail="A valid local email is required.")
    if not name or len(name) > 80:
        raise HTTPException(status_code=422, detail="A shop name between 1 and 80 characters is required.")
    existing = identity.get_allowlist(normalized)
    if existing is not None:
        raise HTTPException(status_code=409, detail="That local email already has a shop.")
    slug = re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-")[:32] or "shop"
    shop_id = f"local-{slug}-{secrets.token_hex(3)}"
    try:
        identity.upsert_allowlist(AllowlistEntry(normalized, shop_id, name, True, is_synthetic=False))
    except sqlite3.IntegrityError as error:
        raise HTTPException(status_code=409, detail="That local email already has a shop.") from error
    return login_with_local_email(normalized, settings, identity)


def get_principal(
    request: Request,
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer),
) -> Principal:
    if credentials is None or credentials.scheme.lower() != "bearer":
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Sign in to continue.")
    store = identity_from_app(request)
    found = store.get_session(credentials.credentials, datetime.now(UTC).isoformat())
    if found is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Session expired. Sign in again.")
    session, allow = found
    return Principal(
        email=allow.email,
        shop_id=allow.shop_id,
        shop_name=allow.shop_name,
        expires_at=datetime.fromisoformat(session.expires_at),
        session_id=hashlib.sha256(credentials.credentials.encode("utf-8")).hexdigest()[:16],
    )


def revoke_session(request: Request, token: str) -> None:
    identity_from_app(request).delete_session(token)
