from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request
from typing import Any, Iterable
from urllib.parse import quote

from .cloud_auth import application_default_credentials, authorize_request


PAGE_SIZE = 100


def encode_value(value: Any) -> dict[str, Any]:
    if isinstance(value, bool):
        return {"booleanValue": value}
    if isinstance(value, int) and not isinstance(value, bool):
        return {"integerValue": str(value)}
    if isinstance(value, float):
        return {"doubleValue": value}
    if value is None:
        return {"nullValue": None}
    if isinstance(value, dict):
        return {"mapValue": {"fields": {key: encode_value(item) for key, item in value.items()}}}
    if isinstance(value, list):
        return {"arrayValue": {"values": [encode_value(item) for item in value]}}
    return {"stringValue": str(value)}


def decode_value(value: dict[str, Any]) -> Any:
    if "stringValue" in value:
        return value["stringValue"]
    if "integerValue" in value:
        return int(value["integerValue"])
    if "doubleValue" in value:
        return value["doubleValue"]
    if "booleanValue" in value:
        return value["booleanValue"]
    if "nullValue" in value:
        return None
    if "mapValue" in value:
        return {key: decode_value(item) for key, item in value["mapValue"].get("fields", {}).items()}
    if "arrayValue" in value:
        return [decode_value(item) for item in value["arrayValue"].get("values", [])]
    return value.get("timestampValue") or value.get("referenceValue") or value


def decode_document(document: dict[str, Any]) -> dict[str, Any]:
    decoded = {key: decode_value(value) for key, value in document.get("fields", {}).items()}
    if document.get("name"):
        decoded["id"] = document["name"].rsplit("/", 1)[-1]
    return decoded


class MemoryFirestore:
    """In-process Firestore stand-in used by tests and by the HTTP adapter."""

    def __init__(self) -> None:
        self.documents: dict[str, dict[str, Any]] = {}

    def put(self, path: str, fields: dict[str, Any]) -> None:
        current = dict(self.documents.get(path, {}))
        current.update(fields)
        current["id"] = path.rsplit("/", 1)[-1]
        self.documents[path] = current

    def get(self, path: str) -> dict[str, Any] | None:
        document = self.documents.get(path)
        return dict(document) if document else None

    def delete(self, path: str) -> None:
        self.documents.pop(path, None)

    def list(self, prefix: str, page_size: int = PAGE_SIZE, page_token: str | None = None) -> tuple[list[dict[str, Any]], str | None]:
        prefix = prefix.strip("/")
        rows = []
        for path, document in sorted(self.documents.items()):
            if path == prefix or not path.startswith(prefix + "/"):
                continue
            remainder = path[len(prefix) + 1 :]
            if "/" in remainder:
                continue
            rows.append(dict(document))
        start = int(page_token or 0)
        page = rows[start : start + page_size]
        next_token = str(start + page_size) if start + page_size < len(rows) else None
        return page, next_token


class FirestoreRepository:
    def __init__(
        self,
        host: str,
        project: str,
        memory: MemoryFirestore | None = None,
        credentials: Any = None,
    ) -> None:
        if host:
            self.host = host if host.startswith("http") else f"http://{host}"
        else:
            self.host = "https://firestore.googleapis.com"
        self.project = project
        self.memory = memory
        self.credentials = credentials
        if self.credentials is None and not host and memory is None:
            self.credentials = application_default_credentials()

    def _documents_url(self, path: str = "") -> str:
        base = f"{self.host.rstrip('/')}/v1/projects/{self.project}/databases/(default)/documents"
        return f"{base}/{quote(path, safe='/')}" if path else base

    def _open(self, request: urllib.request.Request, timeout: int = 2):
        if self.credentials is not None:
            authorize_request(request, self.credentials)
        return urllib.request.urlopen(request, timeout=timeout)

    def get_document(self, path: str) -> dict[str, Any] | None:
        if self.memory is not None:
            return self.memory.get(path)
        url = self._documents_url(path)
        try:
            with self._open(urllib.request.Request(url), timeout=2) as response:
                return decode_document(json.loads(response.read().decode()))
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return None
            raise RuntimeError(f"Firestore document read failed: {path}") from error
        except (OSError, ValueError, urllib.error.URLError) as error:
            raise RuntimeError(f"Firestore document read failed: {path}") from error

    def list_page(
        self,
        path: str,
        page_size: int = PAGE_SIZE,
        page_token: str | None = None,
    ) -> tuple[list[dict[str, Any]], str | None]:
        if self.memory is not None:
            return self.memory.list(path, page_size=page_size, page_token=page_token)
        query = {"pageSize": str(max(1, min(page_size, 300)))}
        if page_token:
            query["pageToken"] = page_token
        url = f"{self._documents_url(path)}?{urllib.parse.urlencode(query)}"
        try:
            with self._open(urllib.request.Request(url), timeout=2) as response:
                body = json.loads(response.read().decode())
            documents = [decode_document(document) for document in body.get("documents", [])]
            return documents, body.get("nextPageToken")
        except (OSError, ValueError, urllib.error.URLError) as error:
            raise RuntimeError(f"Firestore collection read failed: {path}") from error

    def list_documents(self, path: str, page_size: int = PAGE_SIZE) -> list[dict[str, Any]]:
        documents: list[dict[str, Any]] = []
        token: str | None = None
        while True:
            page, token = self.list_page(path, page_size=page_size, page_token=token)
            documents.extend(page)
            if not token:
                return documents

    def put_document(self, path: str, fields: dict[str, Any]) -> None:
        if self.memory is not None:
            self.memory.put(path, fields)
            return
        encoded = {key: encode_value(value) for key, value in fields.items()}
        url = self._documents_url(path)
        body = json.dumps({"fields": encoded}).encode()
        request = urllib.request.Request(url, method="PATCH", data=body, headers={"Content-Type": "application/json"})
        try:
            self._open(request, timeout=2).close()
        except (OSError, urllib.error.URLError) as error:
            raise RuntimeError(f"Firestore document write failed: {path}") from error

    def create_documents(self, documents: Iterable[tuple[str, dict[str, Any]]]) -> None:
        pending = list(documents)
        if not pending:
            return
        if self.memory is not None:
            for path, fields in pending:
                if self.memory.get(path) is None:
                    self.memory.put(path, fields)
            return

        for offset in range(0, len(pending), 500):
            writes = [
                {
                    "update": {
                        "name": self._documents_url(path),
                        "fields": {key: encode_value(value) for key, value in fields.items()},
                    },
                    "currentDocument": {"exists": False},
                }
                for path, fields in pending[offset : offset + 500]
            ]
            request = urllib.request.Request(
                f"{self._documents_url()}:commit",
                method="POST",
                data=json.dumps({"writes": writes}).encode(),
                headers={"Content-Type": "application/json"},
            )
            try:
                self._open(request, timeout=10).close()
            except urllib.error.HTTPError as error:
                batch = pending[offset : offset + 500]
                if error.code in {400, 409} and all(self.get_document(path) is not None for path, _ in batch):
                    continue
                raise RuntimeError("Firestore batch document creation failed.") from error
            except (OSError, ValueError, urllib.error.URLError) as error:
                raise RuntimeError("Firestore batch document creation failed.") from error

    def patch_document(self, path: str, fields: dict[str, Any]) -> None:
        if self.memory is not None:
            current = self.memory.get(path) or {}
            current.update(fields)
            self.memory.put(path, current)
            return
        encoded = {key: encode_value(value) for key, value in fields.items()}
        mask = "&".join("updateMask.fieldPaths=" + quote(key, safe="") for key in fields)
        url = f"{self._documents_url(path)}?{mask}"
        body = json.dumps({"fields": encoded}).encode()
        request = urllib.request.Request(url, method="PATCH", data=body, headers={"Content-Type": "application/json"})
        try:
            self._open(request, timeout=2).close()
        except (OSError, urllib.error.URLError) as error:
            raise RuntimeError(f"Firestore document patch failed: {path}") from error

    def delete_document(self, path: str) -> None:
        if self.memory is not None:
            self.memory.delete(path)
            return
        request = urllib.request.Request(self._documents_url(path), method="DELETE")
        try:
            self._open(request, timeout=2).close()
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return
            raise RuntimeError(f"Firestore document delete failed: {path}") from error
        except (OSError, urllib.error.URLError) as error:
            raise RuntimeError(f"Firestore document delete failed: {path}") from error
