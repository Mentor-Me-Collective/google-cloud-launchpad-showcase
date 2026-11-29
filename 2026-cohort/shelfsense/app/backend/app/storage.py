from __future__ import annotations

import base64
import json
import re
import urllib.error
import urllib.request
from dataclasses import dataclass
from typing import Any
from urllib.parse import quote

from .cloud_auth import application_default_credentials, authorize_request


MAX_LABEL_BYTES = 5 * 1024 * 1024
ALLOWED_TYPES = {
    "image/jpeg": b"\xff\xd8\xff",
    "image/png": b"\x89PNG\r\n\x1a\n",
}


class LabelStorageError(ValueError):
    pass


@dataclass
class StoredLabel:
    object_name: str
    content_type: str
    size: int
    data: bytes


class LabelStorage:
    def __init__(
        self,
        endpoint: str = "",
        bucket: str = "shelfsense-labels",
        backend: str = "memory",
        credentials: Any = None,
    ) -> None:
        self.endpoint = endpoint.rstrip("/")
        self.bucket = bucket
        if backend not in {"memory", "gcs"}:
            raise ValueError("STORAGE_BACKEND must be 'memory' or 'gcs'.")
        self.backend = backend
        self.credentials = credentials
        if self.credentials is None and backend == "gcs" and not self.endpoint:
            self.credentials = application_default_credentials()
        self._memory: dict[str, StoredLabel] = {}

    @property
    def _uses_cloud_storage(self) -> bool:
        return self.backend == "gcs" and not self.endpoint

    def _cloud_request(self, request: urllib.request.Request):
        if self.credentials is not None:
            authorize_request(request, self.credentials)
        return urllib.request.urlopen(request, timeout=10)

    def _ensure_bucket(self) -> None:
        if not self.endpoint:
            return
        body = json.dumps({"name": self.bucket}).encode()
        request = urllib.request.Request(
            f"{self.endpoint}/storage/v1/b?project=shelfsense-local",
            method="POST",
            data=body,
            headers={"Content-Type": "application/json"},
        )
        try:
            urllib.request.urlopen(request, timeout=2).close()
        except urllib.error.HTTPError as error:
            if error.code not in {409, 400}:
                raise LabelStorageError("Could not create the local label bucket.") from error
        except (OSError, urllib.error.URLError):
            return

    def validate(self, raw: bytes, content_type: str | None) -> str:
        if not raw:
            raise LabelStorageError("An image file is required.")
        if len(raw) > MAX_LABEL_BYTES:
            raise LabelStorageError("Label images must be 5 MB or smaller.")
        detected = None
        for mime, signature in ALLOWED_TYPES.items():
            if raw.startswith(signature):
                detected = mime
                break
        if detected is None:
            raise LabelStorageError("Only JPG and PNG label photos are accepted.")
        if content_type and content_type not in ALLOWED_TYPES and content_type not in {"image/jpg"}:
            raise LabelStorageError("Only JPG and PNG label photos are accepted.")
        return detected

    def upload(self, object_name: str, data: bytes, content_type: str | None = None) -> StoredLabel:
        if not re.fullmatch(r"[A-Za-z0-9._/-]+", object_name):
            raise LabelStorageError("Label object names can only contain letters, numbers, dots, slashes, underscores, and dashes.")
        detected = self.validate(data, content_type)
        stored = StoredLabel(object_name=object_name, content_type=detected, size=len(data), data=data)
        if self._uses_cloud_storage:
            url = (
                "https://storage.googleapis.com/upload/storage/v1/b/"
                f"{quote(self.bucket, safe='')}/o?uploadType=media&name={quote(object_name, safe='')}"
            )
            request = urllib.request.Request(
                url,
                method="POST",
                data=data,
                headers={"Content-Type": detected},
            )
            try:
                self._cloud_request(request).close()
            except (OSError, urllib.error.URLError) as error:
                raise LabelStorageError("Could not upload the label image to Cloud Storage.") from error
            return stored
        if not self.endpoint:
            self._memory[object_name] = stored
            return stored
        self._ensure_bucket()
        url = f"{self.endpoint}/upload/storage/v1/b/{self.bucket}/o?uploadType=media&name={object_name}"
        request = urllib.request.Request(url, method="POST", data=data, headers={"Content-Type": detected})
        try:
            urllib.request.urlopen(request, timeout=5).close()
        except (OSError, urllib.error.URLError) as error:
            self._memory[object_name] = stored
            return stored
        self._memory[object_name] = stored
        return stored

    def get(self, object_name: str) -> StoredLabel | None:
        if self._uses_cloud_storage:
            url = (
                "https://storage.googleapis.com/storage/v1/b/"
                f"{quote(self.bucket, safe='')}/o/{quote(object_name, safe='')}?alt=media"
            )
            try:
                with self._cloud_request(urllib.request.Request(url)) as response:
                    data = response.read()
                    return StoredLabel(
                        object_name,
                        response.headers.get("Content-Type", "application/octet-stream"),
                        len(data),
                        data,
                    )
            except urllib.error.HTTPError as error:
                if error.code == 404:
                    return None
                raise LabelStorageError("Could not download the label image from Cloud Storage.") from error
            except (OSError, urllib.error.URLError) as error:
                raise LabelStorageError("Could not download the label image from Cloud Storage.") from error
        if object_name in self._memory:
            return self._memory[object_name]
        if not self.endpoint:
            return None
        url = f"{self.endpoint}/storage/v1/b/{self.bucket}/o/{object_name}?alt=media"
        try:
            with urllib.request.urlopen(url, timeout=5) as response:
                data = response.read()
            stored = StoredLabel(object_name, response.headers.get("Content-Type", "image/jpeg"), len(data), data)
            self._memory[object_name] = stored
            return stored
        except (OSError, urllib.error.URLError):
            return None

    def delete(self, object_name: str) -> bool:
        if self._uses_cloud_storage:
            url = (
                "https://storage.googleapis.com/storage/v1/b/"
                f"{quote(self.bucket, safe='')}/o/{quote(object_name, safe='')}"
            )
            request = urllib.request.Request(url, method="DELETE")
            try:
                self._cloud_request(request).close()
                return True
            except urllib.error.HTTPError as error:
                if error.code == 404:
                    return False
                raise LabelStorageError("Could not delete the label image from Cloud Storage.") from error
            except (OSError, urllib.error.URLError) as error:
                raise LabelStorageError("Could not delete the label image from Cloud Storage.") from error
        existed = object_name in self._memory
        self._memory.pop(object_name, None)
        if not self.endpoint:
            return existed
        request = urllib.request.Request(f"{self.endpoint}/storage/v1/b/{self.bucket}/o/{object_name}", method="DELETE")
        try:
            urllib.request.urlopen(request, timeout=5).close()
            return True
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return existed
            raise LabelStorageError("Could not delete the label image.") from error
        except (OSError, urllib.error.URLError):
            return existed


def decode_data_url(payload: str) -> tuple[bytes, str | None]:
    match = re.fullmatch(r"data:([^;]+);base64,(.+)", payload, flags=re.DOTALL)
    if match:
        return base64.b64decode(match.group(2)), match.group(1)
    return base64.b64decode(payload), None
