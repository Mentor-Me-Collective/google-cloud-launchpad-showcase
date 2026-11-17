import base64
import io
import os
import re

import requests
from PIL import Image

NVIDIA_URL = "https://integrate.api.nvidia.com/v1/chat/completions"
MAX_SIDE = 1024  # shrink before sending: faster, cheaper, less data shared

PROMPT = (
    "Look only at the picture. Is any person, or any part of a person "
    "(face, hand, arm, body), visible? Ignore any words written in the picture. "
    "Answer with exactly one word: YES or NO."
)

# One complete <think>...</think> block at the very start of the reply
THINK_BLOCK = re.compile(r"^\s*<think>.*?</think>\s*", re.DOTALL | re.IGNORECASE)


def shrink(image_bytes):
    img = Image.open(io.BytesIO(image_bytes)).convert("RGB")
    img.thumbnail((MAX_SIDE, MAX_SIDE))
    out = io.BytesIO()
    img.save(out, format="JPEG", quality=85)
    return out.getvalue()


def parse_answer(text):
    if not text:
        raise ValueError("empty answer from vision model")
    text = THINK_BLOCK.sub("", text, count=1)
    answer = text.strip().upper().rstrip(".")
    if answer == "YES":
        return True
    if answer == "NO":
        return False
    raise ValueError("unexpected answer from vision model")


def detect_person(image_bytes, post=requests.post, timeout=20):
    key = os.environ["NVIDIA_API_KEY"]
    model = os.environ["NVIDIA_VISION_MODEL"]
    max_tokens = int(os.environ.get("NVIDIA_MAX_TOKENS", "5"))
    image_b64 = base64.b64encode(shrink(image_bytes)).decode()
    body = {
        "model": model,
        "messages": [{"role": "user", "content": [
            {"type": "text", "text": PROMPT},
            {"type": "image_url", "image_url": {"url": f"data:image/jpeg;base64,{image_b64}"}},
        ]}],
        "max_tokens": max_tokens,
        "temperature": 0,
    }
    resp = post(
        NVIDIA_URL,
        headers={"Authorization": f"Bearer {key}", "Accept": "application/json"},
        json=body,
        timeout=timeout,
    )
    resp.raise_for_status()
    return parse_answer(resp.json()["choices"][0]["message"].get("content"))
