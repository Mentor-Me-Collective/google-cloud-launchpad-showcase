from __future__ import annotations

from typing import Any
from urllib.request import Request as UrlRequest


_CLOUD_PLATFORM_SCOPE = "https://www.googleapis.com/auth/cloud-platform"


def application_default_credentials() -> Any:
    import google.auth
    from google.auth.exceptions import DefaultCredentialsError

    try:
        credentials, _ = google.auth.default(scopes=[_CLOUD_PLATFORM_SCOPE])
        return credentials
    except DefaultCredentialsError as error:
        raise RuntimeError(
            "Google Cloud Application Default Credentials are unavailable. "
            "Attach a runtime service account to Cloud Run."
        ) from error


def authorize_request(request: UrlRequest, credentials: Any) -> None:
    from google.auth.transport.requests import Request as GoogleAuthRequest

    headers: dict[str, str] = {}
    credentials.before_request(
        GoogleAuthRequest(),
        request.get_method(),
        request.full_url,
        headers,
    )
    for name, value in headers.items():
        request.add_unredirected_header(name, value)
