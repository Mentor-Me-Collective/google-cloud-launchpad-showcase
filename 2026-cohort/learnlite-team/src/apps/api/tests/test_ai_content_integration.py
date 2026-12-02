"""AI content module wired into the main API: auth, roles, ownership and contract export.

In-memory only: no Firestore writes, no Gemini or NVIDIA calls (LEARNLITE_MOCK in test mode).
"""
import json
import pathlib

import pytest
from fastapi.testclient import TestClient

from ai_content_api.store import MemoryStore, set_store
from ai_content_api.validate_module import validate_module
from main import app, get_current_user, get_db

BASE = "/api/v1/teacher/ai-content"


class Snapshot:
    def __init__(self, path, data):
        self.id = path[-1]
        self.exists = data is not None
        self.data = data

    def to_dict(self):
        return self.data


class Document:
    def __init__(self, db, path):
        self.db, self.path = db, path

    def get(self):
        return Snapshot(self.path, self.db.records.get(self.path))

    def create(self, data):
        if self.path in self.db.records:
            raise ValueError("Document already exists")
        self.db.records[self.path] = dict(data)

    def update(self, data):
        self.db.records[self.path].update(data)


class Collection:
    def __init__(self, db, path):
        self.db, self.path = db, path

    def document(self, key):
        return Document(self.db, self.path + (key,))


class MemoryDB:
    def __init__(self):
        self.records = {}

    def collection(self, name):
        return Collection(self, (name,))


def sources():
    return [
        {"sourceId": "SRC-GOOG-LLM-01", "title": "Large language models", "publisher": "Google",
         "url": "https://developers.google.com/machine-learning/crash-course/llm", "reuse": "CC BY",
         "text": "Large language models are trained on very large amounts of text. Text is split into tokens, "
                 "which can be whole words, parts of words or punctuation. To generate text, the model predicts "
                 "the most likely next token, adds it, and repeats the process one token at a time."},
        {"sourceId": "SRC-GOOG-HALL-01", "title": "What are AI hallucinations?", "publisher": "Google Cloud",
         "url": "https://cloud.google.com/discover/what-are-ai-hallucinations", "reuse": "Link only",
         "text": "AI hallucinations are incorrect or misleading results that AI models generate. Hallucinations "
                 "are often stated confidently, so they can be hard to notice."},
    ]


def draft_body():
    return {"lessonKey": "m2.l1", "title": "How chatbots build answers",
            "objective": "Explain how a chatbot builds an answer one token at a time.",
            "sources": sources(),
            "counts": {"theory": 3, "multipleChoice": 1, "trueFalse": 1, "spotTheError": 1, "classify": 0}}


@pytest.fixture
def ai_context(monkeypatch):
    monkeypatch.setenv("APP_ENV", "test")
    monkeypatch.setenv("LEARNLITE_MOCK", "1")
    set_store(MemoryStore())
    db = MemoryDB()
    current = {"uid": "teacher-a", "role": "teacher", "email": "a@example.org", "name": "Teacher A"}
    previous = dict(app.dependency_overrides)
    app.dependency_overrides[get_current_user] = lambda: dict(current)
    app.dependency_overrides[get_db] = lambda: db

    def switch(uid, role, **extra):
        current.clear()
        current.update({"uid": uid, "role": role, "email": f"{uid}@example.org", "name": uid, **extra})

    with TestClient(app) as client:
        yield client, db, switch
    app.dependency_overrides.clear()
    app.dependency_overrides.update(previous)


def test_ai_content_requires_authentication():
    app.dependency_overrides.clear()
    with TestClient(app) as client:
        assert client.get(f"{BASE}/status").status_code == 401
        assert client.post(f"{BASE}/drafts", json=draft_body()).status_code == 401


def test_student_is_denied(ai_context):
    client, _, switch = ai_context
    switch("student-1", "student")
    assert client.get(f"{BASE}/status").status_code == 403
    assert client.post(f"{BASE}/drafts", json=draft_body()).status_code == 403


def test_profile_role_alone_does_not_grant_teacher(ai_context):
    client, db, switch = ai_context
    db.records[("users", "user-x")] = {"id": "user-x", "role": "teacher", "status": "active"}
    switch("user-x", "student")  # verified token says student
    assert client.get(f"{BASE}/status").status_code == 403
    assert db.records[("users", "user-x")]["role"] == "student"


def test_inactive_teacher_is_denied(ai_context):
    client, db, switch = ai_context
    db.records[("users", "teacher-off")] = {"id": "teacher-off", "role": "teacher", "status": "suspended"}
    switch("teacher-off", "teacher")
    assert client.get(f"{BASE}/status").status_code == 403


def test_other_teacher_cannot_see_or_change_draft(ai_context):
    client, _, switch = ai_context
    created = client.post(f"{BASE}/drafts", json=draft_body())
    assert created.status_code == 201, created.text
    draft_id = created.json()["draftId"]
    key = created.json()["blocks"][0]["contentKey"]

    switch("teacher-b", "teacher")
    for method, path in [("get", f"/drafts/{draft_id}"), ("post", f"/drafts/{draft_id}/check"),
                         ("post", f"/drafts/{draft_id}/blocks/{key}/approve"),
                         ("post", f"/drafts/{draft_id}/export")]:
        assert getattr(client, method)(BASE + path).status_code == 404, path
    assert client.get(f"{BASE}/drafts").json()["pagination"]["total"] == 0


def test_teacher_full_flow_exports_contract_lesson(ai_context):
    client, _, _ = ai_context
    draft = client.post(f"{BASE}/drafts", json=draft_body()).json()
    assert draft["ownerId"] == "teacher-a"
    draft_id = draft["draftId"]

    first = draft["blocks"][0]["contentKey"]
    blocked = client.post(f"{BASE}/drafts/{draft_id}/blocks/{first}/approve")
    assert blocked.status_code == 409  # must be fact-checked first

    checked = client.post(f"{BASE}/drafts/{draft_id}/check").json()
    for block in checked["blocks"]:
        key = block["contentKey"]
        if "always search the internet" in block.get("body", ""):
            client.post(f"{BASE}/drafts/{draft_id}/blocks/{key}/remove", json={"note": "Unsupported claim"})
        else:
            note = "" if block["check"]["verdict"] == "SUPPORTED" else "Reviewed against the source"
            response = client.post(f"{BASE}/drafts/{draft_id}/blocks/{key}/approve", json={"note": note})
            assert response.status_code == 200, response.text

    exported = client.post(f"{BASE}/drafts/{draft_id}/export", json={"contractMode": "strict"})
    assert exported.status_code == 200, exported.text
    out = exported.json()
    module = {"title": "AI literacy", "subject": "AI", "status": "draft",
              "sources": out["sources"], "lessons": [out["lesson"]]}
    errors, _ = validate_module(module)
    assert errors == []
    assert set(out["lesson"]) == {"title", "position", "blocks"}
    assert out["audit"]["approvedByUid"] == "teacher-a"
