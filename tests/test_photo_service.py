"""Tests for photo_service.py. No real Supabase, database, bucket or NVIDIA calls:
every outside service is replaced with a fake."""
import pytest
from fastapi import HTTPException
from fastapi.testclient import TestClient

import photo_service as svc

AUTH = {"Authorization": "Bearer test-token"}
JPG = {"file": ("item.jpg", b"fake-image-bytes", "image/jpeg")}
URL = "/items/I005/photo"


class FakeConn:
    """Stands in for a database connection / transaction block."""
    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False


@pytest.fixture
def fakes(monkeypatch):
    calls = {"loaded": [], "processed": [], "saved": []}
    state = {
        "school": "school-1",
        "row": ("user-1", "submitted", "school-1"),
        "decision": "ACCEPT",
    }

    monkeypatch.setattr(svc, "verify_user", lambda authorization: "user-1")
    monkeypatch.setattr(svc, "get_conn", lambda: FakeConn())
    monkeypatch.setattr(svc, "load_user_school", lambda conn, user_id: state["school"])

    def fake_load(conn, item_id):
        calls["loaded"].append(item_id)
        return state["row"]
    monkeypatch.setattr(svc, "load_item", fake_load)

    def fake_process(data, item_id):
        calls["processed"].append(len(data))
        d = state["decision"]
        folder = "items" if d == "ACCEPT" else "held"
        return {
            "decision": d,
            "reason": "test",
            "photo_ref": None if d == "REJECT" else f"{folder}/{item_id}/abc.jpg",
            "photo_hash": None if d == "REJECT" else "abc",
        }
    monkeypatch.setattr(svc.ps, "process_upload", fake_process)

    def fake_save(conn, item_id, user_id, school_id, photo_ref, photo_hash):
        calls["saved"].append((item_id, user_id, school_id, photo_ref, photo_hash))
    monkeypatch.setattr(svc, "save_photo", fake_save)

    return TestClient(svc.app), state, calls


# ---- the upload endpoint ------------------------------------------------------

def test_no_login_is_401():
    r = TestClient(svc.app).post(URL, files=JPG)
    assert r.status_code == 401


def test_accepted_photo_is_saved(fakes):
    client, state, calls = fakes
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 200
    assert calls["saved"] == [("I005", "user-1", "school-1", "items/I005/abc.jpg", "abc")]


def test_rejected_photo_is_400_and_not_saved(fakes):
    client, state, calls = fakes
    state["decision"] = "REJECT"
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 400
    assert calls["saved"] == []


def test_held_photo_is_202_and_not_saved(fakes):
    client, state, calls = fakes
    state["decision"] = "HOLD_FOR_REVIEW"
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 202
    assert r.json()["photo_ref"].startswith("held/")
    assert calls["saved"] == []


@pytest.mark.parametrize("bad_id", ["abc", "I5", "I005x", "i005"])
def test_bad_item_id_is_404_and_database_never_touched(fakes, bad_id):
    client, state, calls = fakes
    r = client.post(f"/items/{bad_id}/photo", files=JPG, headers=AUTH)
    assert r.status_code == 404
    assert calls["loaded"] == []
    assert calls["processed"] == []


def test_no_school_on_profile_is_403(fakes):
    client, state, calls = fakes
    state["school"] = None
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 403
    assert calls["processed"] == []


def test_item_from_other_school_is_403_and_photo_never_checked(fakes):
    client, state, calls = fakes
    state["row"] = ("user-1", "submitted", "school-2")
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 403
    assert calls["processed"] == []


def test_not_lister_is_403_and_photo_never_checked(fakes):
    client, state, calls = fakes
    state["row"] = ("someone-else", "submitted", "school-1")
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 403
    assert calls["processed"] == []


def test_seed_item_with_no_lister_is_403(fakes):
    client, state, calls = fakes
    state["row"] = (None, "submitted", "school-1")
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 403


def test_missing_item_is_404(fakes):
    client, state, calls = fakes
    state["row"] = None
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 404


def test_item_already_confirmed_is_409(fakes):
    client, state, calls = fakes
    state["row"] = ("user-1", "confirmed", "school-1")
    r = client.post(URL, files=JPG, headers=AUTH)
    assert r.status_code == 409
    assert calls["processed"] == []


def test_huge_upload_is_capped(fakes):
    client, state, calls = fakes
    big = {"file": ("big.jpg", b"x" * (svc.ps.MAX_BYTES + 1000), "image/jpeg")}
    client.post(URL, files=big, headers=AUTH)
    assert calls["processed"] == [svc.MAX_UPLOAD]


def test_security_headers_and_no_docs_page():
    client = TestClient(svc.app)
    r = client.get("/health")
    assert r.status_code == 200
    assert r.headers["X-Content-Type-Options"] == "nosniff"
    assert r.headers["X-Frame-Options"] == "DENY"
    assert "frame-ancestors 'none'" in r.headers["Content-Security-Policy"]
    assert r.headers["Cache-Control"] == "no-store"
    assert client.get("/docs").status_code == 404


# ---- verify_user (Supabase login check) ---------------------------------------

class FakeResp:
    def __init__(self, code, body=None):
        self.status_code = code
        self._body = body or {}

    def json(self):
        return self._body


@pytest.fixture
def supabase_env(monkeypatch):
    monkeypatch.setenv("SUPABASE_URL", "https://example.supabase.co")
    monkeypatch.setenv("SUPABASE_ANON_KEY", "test-anon")


def test_verify_user_good_token(monkeypatch, supabase_env):
    seen = {}

    def fake_get(url, headers, timeout):
        seen["url"] = url
        seen["headers"] = headers
        return FakeResp(200, {"id": "user-1"})
    monkeypatch.setattr(svc.requests, "get", fake_get)
    assert svc.verify_user("Bearer abc") == "user-1"
    assert seen["url"] == "https://example.supabase.co/auth/v1/user"
    assert seen["headers"]["Authorization"] == "Bearer abc"


def test_verify_user_bad_token_is_401(monkeypatch, supabase_env):
    monkeypatch.setattr(svc.requests, "get", lambda url, headers, timeout: FakeResp(401))
    with pytest.raises(HTTPException) as e:
        svc.verify_user("Bearer stolen-or-expired")
    assert e.value.status_code == 401


def test_verify_user_supabase_down_is_503(monkeypatch, supabase_env):
    def boom(url, headers, timeout):
        raise ConnectionError("down")
    monkeypatch.setattr(svc.requests, "get", boom)
    with pytest.raises(HTTPException) as e:
        svc.verify_user("Bearer abc")
    assert e.value.status_code == 503


def test_verify_user_wrong_format_never_calls_supabase(monkeypatch, supabase_env):
    def should_not_run(*a, **k):
        raise AssertionError("Supabase should not be called")
    monkeypatch.setattr(svc.requests, "get", should_not_run)
    with pytest.raises(HTTPException) as e:
        svc.verify_user("Basic abc")
    assert e.value.status_code == 401


# ---- save_photo (database write) ----------------------------------------------

class FakeCursor:
    def __init__(self, rowcount):
        self.rowcount = rowcount


class FakeTxConn:
    def __init__(self, rowcount):
        self.rowcount = rowcount
        self.sql = []

    def transaction(self):
        return FakeConn()

    def execute(self, sql, params=None):
        self.sql.append((sql, params))
        return FakeCursor(self.rowcount)


def test_save_photo_sets_token_first_and_rechecks_everything(monkeypatch):
    monkeypatch.setenv("RW_INTERNAL_TOKEN", "test-internal-token")
    events = []
    monkeypatch.setattr(svc, "record_photo_event", lambda *a: events.append(a))
    conn = FakeTxConn(1)
    svc.save_photo(conn, "I005", "user-1", "school-1", "items/I005/abc.jpg", "abc")
    assert "set_config('rw.internal'" in conn.sql[0][0]
    assert conn.sql[0][1] == ("test-internal-token",)
    sql, params = conn.sql[1]
    assert sql.startswith("UPDATE items")
    assert params == ("items/I005/abc.jpg", "abc", "I005", "user-1", "school-1", "submitted")
    assert len(events) == 1


def test_save_photo_item_changed_is_409(monkeypatch):
    monkeypatch.setenv("RW_INTERNAL_TOKEN", "test-internal-token")
    events = []
    monkeypatch.setattr(svc, "record_photo_event", lambda *a: events.append(a))
    conn = FakeTxConn(0)
    with pytest.raises(HTTPException) as e:
        svc.save_photo(conn, "I005", "user-1", "school-1", "items/I005/abc.jpg", "abc")
    assert e.value.status_code == 409
    assert events == []


def test_save_photo_without_token_saves_nothing(monkeypatch):
    monkeypatch.delenv("RW_INTERNAL_TOKEN", raising=False)
    conn = FakeTxConn(1)
    with pytest.raises(KeyError):
        svc.save_photo(conn, "I005", "user-1", "school-1", "items/I005/abc.jpg", "abc")
    assert conn.sql == []