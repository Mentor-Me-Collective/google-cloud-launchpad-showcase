from app.firestore import decode_document


def test_decode_firestore_document_preserves_id_and_types() -> None:
    document = {
        "name": "projects/demo/databases/(default)/documents/shops/s/products/p1",
        "fields": {
            "name": {"stringValue": "Bread"},
            "units": {"integerValue": "18"},
            "enabled": {"booleanValue": True},
            "missing": {"nullValue": None},
        },
    }
    assert decode_document(document) == {
        "id": "p1",
        "name": "Bread",
        "units": 18,
        "enabled": True,
        "missing": None,
    }
