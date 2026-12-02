from types import SimpleNamespace

from ai_content_api import pipeline


def test_gemini_client_remains_open_during_generation(monkeypatch):

    class FakeClient:

        def __init__(self):
            self.active = False
            self.closed = False
            self.models = self

        def __enter__(self):
            self.active = True
            return self

        def __exit__(self, *args):
            self.active = False
            self.closed = True

        def generate_content(self, **kwargs):

            assert self.active
            assert not self.closed

            return SimpleNamespace(
                parsed={
                    "blocks": [
                        {
                            "style": "theory",
                            "title": "Test block"
                        }
                    ]
                }
            )

    client = FakeClient()

    monkeypatch.setattr(
        pipeline,
        "_gemini_client",
        lambda: client
    )

    blocks = pipeline.call_gemini("Test lesson")

    assert len(blocks) == 1
    assert client.closed
