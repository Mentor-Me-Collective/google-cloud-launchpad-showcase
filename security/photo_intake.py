from datetime import datetime, timezone
import json
import hashlib
import io
from PIL import Image, ImageOps

MAX_BYTES = 5 * 1024 * 1024    # 5 MB limit
MAX_PIXELS = 50_000_000         # 50 megapixel limit
ALLOWED = {"JPEG", "PNG"}      # only real photos allowed


# T8: Block fake, oversized, or "pixel bomb" files
def validate_upload(data):
    if len(data) > MAX_BYTES:
        raise ValueError("rejected: file too large")
    try:
        Image.open(io.BytesIO(data)).verify()
        img = Image.open(io.BytesIO(data))
    except Image.DecompressionBombError:
        raise ValueError("rejected: image dimensions too large")
    except Exception:
        raise ValueError("rejected: not a real image")
    if img.format not in ALLOWED:
        raise ValueError("rejected: file type not allowed")
    width, height = img.size
    if width * height > MAX_PIXELS:
        raise ValueError("rejected: image dimensions too large")
    return img


# T5: Remove GPS and all other hidden data
def strip_metadata(img):
    img = ImageOps.exif_transpose(img)
    img = img.convert("RGB")
    clean = Image.frombytes(img.mode, img.size, img.tobytes())
    out = io.BytesIO()
    clean.save(out, format="JPEG", quality=90)
    return out.getvalue()


# T3: Reject photos with people in them
def check_people(image_bytes, detect_person):
    try:
        has_person = detect_person(image_bytes)
    except Exception:
        return "HOLD_FOR_REVIEW"
    if has_person:
        return "REJECT"
    return "ACCEPT"


# Fingerprint: SHA-256 hash of the cleaned photo for the evidence chain
def photo_fingerprint(clean_bytes):
    return hashlib.sha256(clean_bytes).hexdigest()

# Decision log: one JSON line per decision, for security monitoring
LOG_PATH = "security_decisions.log"

def log_decision(check, decision, reason, fingerprint=None, log_path=LOG_PATH):
    entry = {
        "ts": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "check": check,
        "decision": decision,
        "reason": reason,
        "fingerprint": fingerprint,
    }
    with open(log_path, "a") as f:
        f.write(json.dumps(entry, sort_keys=True) + "\n")
    return entry 

# Full intake pipeline: every check in order, every decision logged
def process_upload(data, detect_person, log_path=LOG_PATH):
    try:
        img = validate_upload(data)
    except ValueError as e:
        log_decision("T8", "REJECT", str(e), log_path=log_path)
        return "REJECT", None
    clean = strip_metadata(img)
    result = check_people(clean, detect_person)
    if result != "ACCEPT":
        reason = "person detected" if result == "REJECT" else "AI check failed"
        log_decision("T3", result, reason, log_path=log_path)
        return result, None
    fp = photo_fingerprint(clean)
    log_decision("ALL", "ACCEPT", "passed all checks", fp, log_path=log_path)
    return "ACCEPT", fp
