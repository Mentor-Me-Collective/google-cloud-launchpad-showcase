import json
import io
import pytest
from PIL import Image
from photo_intake import validate_upload, strip_metadata, check_people, photo_fingerprint, process_upload


def read(name):
    with open(f"test_files/{name}", "rb") as f:
        return f.read()


# --- T8 tests: block fake or oversized files ---
def test_fake_image_is_rejected():
    with pytest.raises(ValueError):
        validate_upload(read("fake.jpg"))

def test_huge_file_is_rejected():
    with pytest.raises(ValueError):
        validate_upload(read("huge.jpg"))

def test_real_jpg_is_accepted():
    img = validate_upload(read("supplies.jpg"))
    assert img.format == "JPEG"

def test_real_png_is_accepted():
    img = validate_upload(read("pencil.png"))
    assert img.format == "PNG"


# --- T5 test: remove GPS and hidden data ---
def test_gps_is_removed():
    img = validate_upload(read("gps_test.jpg"))
    clean = strip_metadata(img)
    with open("test_files/cleaned.jpg", "wb") as f:
        f.write(clean)
    assert len(Image.open(io.BytesIO(clean)).getexif()) == 0


# --- T3 tests: reject photos with people (fake AI for now) ---
def test_person_is_rejected():
    assert check_people(b"x", lambda b: True) == "REJECT"

def test_no_person_is_accepted():
    assert check_people(b"x", lambda b: False) == "ACCEPT"

def test_ai_failure_is_held():
    def broken_ai(b):
        raise RuntimeError("AI is down")
    assert check_people(b"x", broken_ai) == "HOLD_FOR_REVIEW"


# --- Fingerprint tests: SHA-256 for the evidence chain ---
def test_fingerprint_is_consistent():
    clean = strip_metadata(validate_upload(read("supplies.jpg")))
    assert photo_fingerprint(clean) == photo_fingerprint(clean)

def test_fingerprint_detects_tampering():
    clean = strip_metadata(validate_upload(read("supplies.jpg")))
    tampered = clean[:-1] + bytes([clean[-1] ^ 1])
    assert photo_fingerprint(clean) != photo_fingerprint(tampered)

def test_fingerprint_is_sha256_format():
    clean = strip_metadata(validate_upload(read("supplies.jpg")))
    assert len(photo_fingerprint(clean)) == 64


# --- Pixel bomb test: tiny file, huge image ---
def test_pixel_bomb_is_rejected():
    data = read("pixel_bomb.png")
    assert len(data) < 5 * 1024 * 1024
    with pytest.raises(ValueError, match="dimensions too large"):
        validate_upload(data)

# --- Decision log tests ---
def read_log(path):
    with open(path) as f:
        return [json.loads(line) for line in f]

def test_log_records_rejection(tmp_path):
    log = tmp_path / "decisions.log"
    decision, fp = process_upload(read("fake.jpg"), lambda b: False, log)
    entry = read_log(log)[-1]
    assert decision == "REJECT" and fp is None
    assert entry["check"] == "T8"
    assert entry["reason"] == "rejected: not a real image"

def test_log_records_acceptance_with_fingerprint(tmp_path):
    log = tmp_path / "decisions.log"
    decision, fp = process_upload(read("supplies.jpg"), lambda b: False, log)
    entry = read_log(log)[-1]
    assert decision == "ACCEPT"
    assert entry["fingerprint"] == fp and len(fp) == 64

def test_log_records_hold_when_ai_fails(tmp_path):
    def broken_ai(b):
        raise RuntimeError("AI is down")
    log = tmp_path / "decisions.log"
    decision, fp = process_upload(read("supplies.jpg"), broken_ai, log)
    entry = read_log(log)[-1]
    assert decision == "HOLD_FOR_REVIEW"
    assert entry["reason"] == "AI check failed"

def test_log_holds_only_needed_fields(tmp_path):
    log = tmp_path / "decisions.log"
    process_upload(read("gps_test.jpg"), lambda b: False, log)
    entry = read_log(log)[-1]
    assert set(entry) == {"ts", "check", "decision", "reason", "fingerprint"}
# --- Hidden payload test: code tacked onto a real photo ---
def test_hidden_payload_is_removed():
    data = read("hidden_payload.jpg")
    assert b"HIDDEN-PAYLOAD-TEST" in data
    img = validate_upload(data)
    clean = strip_metadata(img)
    assert b"HIDDEN-PAYLOAD-TEST" not in clean
