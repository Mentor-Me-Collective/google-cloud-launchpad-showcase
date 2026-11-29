from __future__ import annotations

import base64
import json
import socket
import urllib.error
import urllib.request
from typing import Any


def service_reachable(host: str) -> bool:
    if not host:
        return False
    address = host.replace("http://", "").replace("https://", "").split("/", 1)[0]
    if ":" not in address:
        return False
    hostname, port = address.rsplit(":", 1)
    try:
        with socket.create_connection((hostname, int(port)), timeout=0.5):
            return True
    except (OSError, ValueError):
        return False


def publish_event(host: str, project: str, topic: str, payload: dict[str, Any]) -> bool:
    if not host:
        return False
    base = host if host.startswith("http") else f"http://{host}"
    topic_url = f"{base.rstrip('/')}/v1/projects/{project}/topics/{topic}"
    try:
        request = urllib.request.Request(topic_url, method="PUT", data=b"{}", headers={"Content-Type": "application/json"})
        urllib.request.urlopen(request, timeout=1).close()
        encoded = base64.b64encode(json.dumps(payload).encode()).decode()
        body = json.dumps({"messages": [{"data": encoded}]}).encode()
        request = urllib.request.Request(f"{topic_url}:publish", method="POST", data=body, headers={"Content-Type": "application/json"})
        urllib.request.urlopen(request, timeout=1).close()
        return True
    except (OSError, urllib.error.URLError):
        return False


def mirror_document(host: str, project: str, path: str, fields: dict[str, Any]) -> bool:
    if not host:
        return False
    base = host if host.startswith("http") else f"http://{host}"
    encoded: dict[str, dict[str, Any]] = {}
    for key, value in fields.items():
        if isinstance(value, bool):
            encoded[key] = {"booleanValue": value}
        elif isinstance(value, int):
            encoded[key] = {"integerValue": str(value)}
        elif isinstance(value, float):
            encoded[key] = {"doubleValue": value}
        elif isinstance(value, dict):
            encoded[key] = {"mapValue": {"fields": _encode_fields(value)}}
        elif isinstance(value, list):
            encoded[key] = {"arrayValue": {"values": [_encode_value(item) for item in value]}}
        elif value is None:
            encoded[key] = {"nullValue": None}
        else:
            encoded[key] = {"stringValue": str(value)}
    url = f"{base.rstrip('/')}/v1/projects/{project}/databases/(default)/documents/{path}"
    try:
        body = json.dumps({"fields": encoded}).encode()
        request = urllib.request.Request(url, method="PATCH", data=body, headers={"Content-Type": "application/json"})
        urllib.request.urlopen(request, timeout=1).close()
        return True
    except (OSError, urllib.error.URLError):
        return False


def _encode_value(value: Any) -> dict[str, Any]:
    return _encode_fields({"value": value})["value"]


def _encode_fields(fields: dict[str, Any]) -> dict[str, dict[str, Any]]:
    encoded: dict[str, dict[str, Any]] = {}
    for key, value in fields.items():
        if isinstance(value, bool):
            encoded[key] = {"booleanValue": value}
        elif isinstance(value, int):
            encoded[key] = {"integerValue": str(value)}
        elif isinstance(value, float):
            encoded[key] = {"doubleValue": value}
        elif isinstance(value, dict):
            encoded[key] = {"mapValue": {"fields": _encode_fields(value)}}
        elif isinstance(value, list):
            encoded[key] = {"arrayValue": {"values": [_encode_value(item) for item in value]}}
        elif value is None:
            encoded[key] = {"nullValue": None}
        else:
            encoded[key] = {"stringValue": str(value)}
    return encoded


def count_documents(host: str, project: str, path: str) -> int:
    if not host:
        return 0
    base = host if host.startswith("http") else f"http://{host}"
    url = f"{base.rstrip('/')}/v1/projects/{project}/databases/(default)/documents/{path}"
    try:
        with urllib.request.urlopen(url, timeout=1) as response:
            body = json.loads(response.read().decode())
        return len(body.get("documents", []))
    except (OSError, ValueError, urllib.error.URLError):
        return 0
