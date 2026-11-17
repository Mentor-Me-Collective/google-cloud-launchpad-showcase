import base64
import io

import pytest
from PIL import Image

from nvidia_person import detect_person, parse_answer, MAX_SIDE
from photo_intake import check_people, strip_metadata, validate_upload


class FakeResponse:
    def __init__(self, answer, status=200):
        self.answer = answer
        self.status = status

    def raise_for_status(self):
        if self.status >= 400:
            raise RuntimeError(f"HTTP {self.status}")

    def json(self):
        return {"choices": [{"message": {"content": self.answer}}]}


def fake_post(answer, status=200, seen=None):
    def post(url, headers, json, timeout):
        if seen is not None:
            seen.update(url=url, headers=headers, body=json)
        return FakeResponse(answer, status)
    return post


@pytest.fixture
def env(monkeypatch):
    monkeypatch.setenv("NVIDIA_API_KEY", "test-key-not-real")
    monkeypatch.setenv("NVIDIA_VISION_MODEL", "test/model")


def photo():
    with open("test_files/supplies.jpg", "rb") as f:
        return strip_metadata(validate_upload(f.read()))


def big_photo():
    out = io.BytesIO()
    Image.new("RGB", (3000, 2000), "white").save(out, format="JPEG")
    return out.getvalue()


def test_yes_means_person(env):
    assert detect_person(photo(), post=fake_post("YES")) is True


def test_no_means_no_person(env):
    assert detect_person(photo(), post=fake_post("No.")) is False


def test_unexpected_answer_is_held(env):
    ai = lambda b: detect_person(b, post=fake_post("Sure! No person here."))
    assert check_people(photo(), ai) == "HOLD_FOR_REVIEW"


def test_server_error_is_held(env):
    ai = lambda b: detect_person(b, post=fake_post("NO", status=500))
    assert check_people(photo(), ai) == "HOLD_FOR_REVIEW"


def test_missing_key_is_held(monkeypatch):
    monkeypatch.delenv("NVIDIA_API_KEY", raising=False)
    monkeypatch.setenv("NVIDIA_VISION_MODEL", "test/model")
    ai = lambda b: detect_person(b, post=fake_post("NO"))
    assert check_people(photo(), ai) == "HOLD_FOR_REVIEW"


def test_key_only_in_header_and_image_shrunk(env):
    seen = {}
    detect_person(big_photo(), post=fake_post("NO", seen=seen))
    assert seen["headers"]["Authorization"] == "Bearer test-key-not-real"
    assert "test-key-not-real" not in str(seen["body"])
    url = seen["body"]["messages"][0]["content"][1]["image_url"]["url"]
    sent = Image.open(io.BytesIO(base64.b64decode(url.split(",", 1)[1])))
    assert max(sent.size) <= MAX_SIDE


# --- Thinking-model answers ---
def test_think_block_then_no():
    assert parse_answer("<think>I see pencils and paper, no people.</think>\nNO") is False


def test_think_block_then_yes():
    assert parse_answer("<think>A hand is holding a ruler.</think> Yes.") is True


def test_unfinished_think_is_held():
    with pytest.raises(ValueError):
        parse_answer("<think>The image shows a desk with")


def test_answer_buried_in_sentence_is_held():
    with pytest.raises(ValueError):
        parse_answer("The image shows pencils. NO")


def test_two_answers_is_held():
    with pytest.raises(ValueError):
        parse_answer("<think>a</think> NO <think>b</think> YES")


def test_empty_answer_is_held():
    with pytest.raises(ValueError):
        parse_answer(None)
