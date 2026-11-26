"""Runs the REAL photo_security.process_upload with real item ids (only NVIDIA and the
bucket are faked), so a mismatch like int("I005") can't slip through again."""
import io

import pytest
from PIL import Image

import photo_security as ps


def real_jpeg():
    buf = io.BytesIO()
    Image.new("RGB", (300, 300), (200, 60, 60)).save(buf, "JPEG")
    return buf.getvalue()


def run(item_id):
    stored = []
    result = ps.process_upload(
        real_jpeg(),
        item_id,
        detect=lambda *a, **k: False,                    # "no person"
        store=lambda path, data: stored.append(path),    # fake bucket
        out=io.StringIO(),                               # keep the log quiet
    )
    return result, stored


def test_real_item_id_is_accepted_and_used_in_the_path():
    result, stored = run("I005")
    assert result["decision"] == "ACCEPT"
    assert result["photo_ref"].startswith("items/I005/")
    assert stored == [result["photo_ref"]]


@pytest.mark.parametrize("bad_id", ["5", "abc", "i005", "I5", "../I005", "I005/../x", "", None])
def test_bad_item_id_is_rejected_and_nothing_stored(bad_id):
    result, stored = run(bad_id)
    assert result["decision"] == "REJECT"
    assert result["reason"] == "invalid item"
    assert stored == []