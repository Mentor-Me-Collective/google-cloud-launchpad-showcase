from __future__ import annotations

import base64
import json
import urllib.error
import urllib.request
from collections import defaultdict
from typing import Any, Callable

from .emulators import publish_event


MAX_ATTEMPTS = 3


class PubSubConsumer:
    def __init__(self, host: str, project: str) -> None:
        self.host = "" if not host else host if host.startswith("http") else f"http://{host}"
        self.project = project
        self._memory: dict[str, list[dict[str, Any]]] = defaultdict(list)
        self._attempts: dict[str, int] = defaultdict(int)
        self._in_flight: dict[str, tuple[str, dict[str, Any]]] = {}

    def _url(self, path: str) -> str:
        return f"{self.host.rstrip('/')}/v1/projects/{self.project}/{path}"

    def ensure_topic(self, topic: str) -> None:
        if not self.host:
            return
        request = urllib.request.Request(self._url(f"topics/{topic}"), method="PUT", data=b"{}", headers={"Content-Type": "application/json"})
        try:
            urllib.request.urlopen(request, timeout=2).close()
        except (OSError, urllib.error.URLError):
            return

    def ensure_subscription(self, topic: str, subscription: str) -> None:
        self.ensure_topic(topic)
        if not self.host:
            return
        body = json.dumps({"topic": f"projects/{self.project}/topics/{topic}"}).encode()
        request = urllib.request.Request(
            self._url(f"subscriptions/{subscription}"),
            method="PUT",
            data=body,
            headers={"Content-Type": "application/json"},
        )
        try:
            urllib.request.urlopen(request, timeout=2).close()
        except (OSError, urllib.error.URLError):
            return

    def publish(self, topic: str, payload: dict[str, Any]) -> bool:
        if not self.host:
            self._memory[topic].append(payload)
            return True
        return publish_event(self.host, self.project, topic, payload)

    def pull(self, subscription: str, topic: str, max_messages: int = 20) -> list[dict[str, Any]]:
        if not self.host:
            messages = []
            for item in list(self._memory[topic][:max_messages]):
                ack_id = f"mem-{topic}-{id(item)}"
                self._in_flight[ack_id] = (topic, item)
                messages.append({"ackId": ack_id, "data": item, "topic": topic})
            return messages
        self.ensure_subscription(topic, subscription)
        body = json.dumps({"maxMessages": max_messages}).encode()
        request = urllib.request.Request(
            f"{self._url(f'subscriptions/{subscription}')}:pull",
            method="POST",
            data=body,
            headers={"Content-Type": "application/json"},
        )
        try:
            with urllib.request.urlopen(request, timeout=3) as response:
                payload = json.loads(response.read().decode())
        except (OSError, ValueError, urllib.error.URLError):
            return []
        messages = []
        for received in payload.get("receivedMessages", []):
            encoded = received.get("message", {}).get("data", "")
            try:
                data = json.loads(base64.b64decode(encoded).decode())
            except (ValueError, json.JSONDecodeError):
                data = {"raw": encoded}
            messages.append({"ackId": received.get("ackId", ""), "data": data, "topic": topic})
        return messages

    def ack(self, subscription: str, ack_ids: list[str]) -> None:
        if not ack_ids:
            return
        if not self.host:
            for ack_id in ack_ids:
                if ack_id in self._in_flight:
                    topic, item = self._in_flight.pop(ack_id)
                    if item in self._memory[topic]:
                        self._memory[topic].remove(item)
            return
        body = json.dumps({"ackIds": ack_ids}).encode()
        request = urllib.request.Request(
            f"{self._url(f'subscriptions/{subscription}')}:acknowledge",
            method="POST",
            data=body,
            headers={"Content-Type": "application/json"},
        )
        try:
            urllib.request.urlopen(request, timeout=2).close()
        except (OSError, urllib.error.URLError):
            return

    def consume(
        self,
        topic: str,
        handler: Callable[[dict[str, Any]], None],
        subscription: str | None = None,
        dead_letter_topic: str | None = None,
    ) -> dict[str, int]:
        subscription = subscription or f"{topic}-workers"
        dead_letter_topic = dead_letter_topic or f"{topic}-dlq"
        processed = 0
        failed = 0
        dead_lettered = 0
        messages = self.pull(subscription, topic)
        acks: list[str] = []
        for message in messages:
            try:
                handler(message["data"])
                acks.append(message["ackId"])
                processed += 1
            except Exception:
                failed += 1
                key = str(message.get("ackId") or message)
                self._attempts[key] += 1
                if self._attempts[key] >= MAX_ATTEMPTS:
                    self.publish(dead_letter_topic, {"topic": topic, "payload": message["data"], "attempts": self._attempts[key]})
                    acks.append(message["ackId"])
                    dead_lettered += 1
        self.ack(subscription, acks)
        return {"processed": processed, "failed": failed, "deadLettered": dead_lettered}
