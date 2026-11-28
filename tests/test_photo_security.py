import io
import json

import pytest
from PIL import Image

import photo_security as ps


def jpeg(size=(800, 600), with_exif=False):
    img = Image.new("RGB", size, "white")
    out = io.BytesIO()
    if with_exif:
        exif = Image.Exif()
        exif[0x010F] = "TestPhoneMaker"
        img.save(out, format="JPEG", exif=exif)
    else:
        img.save(out, format="JPEG")
    return out.getvalue()


class FakeStore:
    def __init__(self, fail=False):
        self.saved = {}
        self.fail = fail

    def __call__(self, path, data):
        if self.fail:
            raise RuntimeError("bucket down")
        self.saved[path] = data
        return path


def no_person(b):
    return False


def person(b):
    return True


def broken_ai(b):
    raise RuntimeError("AI down")


def run(data, item_id="I042", detect=no_person, store=None):
    store = store if store is not None else FakeStore()
    out = io.StringIO()
    result = ps.process_upload(data, item_id, detect=detect, store=store, out=out)
    logs = [json.loads(line) for line in out.getvalue().splitlines()]
    return result, store, logs


KEYS = {"decision", "reason", "photo_ref", "photo_hash"}


def test_accept_stores_only_clean_photo():
    result, store, logs = run(jpeg(with_exif=True))
    assert set(result) == KEYS
    assert result["decision"] == "ACCEPT"
    assert result["photo_ref"] == f"items/I042/{result['photo_hash']}.jpg"
    saved = store.saved[result["photo_ref"]]
    assert ps.photo_fingerprint(saved) == result["photo_hash"]
    assert len(Image.open(io.BytesIO(saved)).getexif()) == 0
    assert logs[-1]["decision"] == "ACCEPT"


def test_fake_file_rejected():
    result, store, _ = run(b"MZ this is a program, not a photo" * 50)
    assert result == {"decision": "REJECT", "reason": "not a real image",
                      "photo_ref": None, "photo_hash": None}
    assert store.saved == {}


def test_oversized_rejected():
    result, _, _ = run(b"0" * (ps.MAX_BYTES + 1))
    assert result["decision"] == "REJECT"
    assert result["reason"] == "file too large"


def test_pixel_bomb_rejected():
    out = io.BytesIO()
    Image.new("L", (8000, 8000)).save(out, format="PNG")
    result, _, _ = run(out.getvalue())
    assert result["decision"] == "REJECT"
    assert result["reason"] == "image dimensions too large"


def test_person_rejected_and_never_stored():
    result, store, _ = run(jpeg(), detect=person)
    assert result["decision"] == "REJECT"
    assert store.saved == {}


def test_ai_failure_held_privately():
    result, store, _ = run(jpeg(), detect=broken_ai)
    assert result["decision"] == "HOLD_FOR_REVIEW"
    assert result["photo_ref"].startswith("held/I042/")
    assert result["photo_ref"] in store.saved


def test_storage_failure_never_raises():
    result, _, _ = run(jpeg(), store=FakeStore(fail=True))
    assert result["decision"] == "REJECT"
    assert result["photo_ref"] is None


def test_hidden_payload_removed():
    result, store, _ = run(jpeg() + b"HIDDEN-PAYLOAD-TEST")
    assert result["decision"] == "ACCEPT"
    assert b"HIDDEN-PAYLOAD-TEST" not in store.saved[result["photo_ref"]]


@pytest.mark.parametrize("bad_id", ["../../etc", "abc", None, -1, 0])
def test_bad_item_id_rejected(bad_id):
    result, store, _ = run(jpeg(), item_id=bad_id)
    assert result["decision"] == "REJECT"
    assert store.saved == {}


def test_log_has_only_safe_fields():
    _, _, logs = run(jpeg())
    assert set(logs[-1]) == {"severity", "event", "ts", "item_id", "check",
                             "decision", "reason", "photo_hash"}


def test_thinking_answers():
    assert ps.parse_answer("<think>pencils only</think> NO") is False
    with pytest.raises(ValueError):
        ps.parse_answer("The image shows pencils. NO")


class OkResponse:
    def raise_for_status(self):
        pass

    def json(self):
        return {"choices": [{"message": {"content": "NO"}}]}


def capture_post(seen):
    def post(url, headers, json, timeout):
        seen["body"] = json
        return OkResponse()
    return post


def test_thinking_off_setting_is_sent(monkeypatch):
    monkeypatch.setenv("NVIDIA_API_KEY", "test-key-not-real")
    monkeypatch.setenv("NVIDIA_VISION_MODEL", "test/model")
    monkeypatch.setenv("NVIDIA_ENABLE_THINKING", "false")
    seen = {}
    assert ps.detect_person(jpeg(), post=capture_post(seen)) is False
    assert seen["body"]["chat_template_kwargs"] == {"enable_thinking": False}


def test_thinking_setting_not_sent_by_default(monkeypatch):
    monkeypatch.setenv("NVIDIA_API_KEY", "test-key-not-real")
    monkeypatch.setenv("NVIDIA_VISION_MODEL", "test/model")
    monkeypatch.delenv("NVIDIA_ENABLE_THINKING", raising=False)
    seen = {}
    ps.detect_person(jpeg(), post=capture_post(seen))
    assert "chat_template_kwargs" not in seen["body"]
