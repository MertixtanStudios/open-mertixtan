"""Open Mertixtan: the brain retries a rate limit, drops tools a provider rejects,
waits longer for a model on this PC and tells the user why it failed, in Turkish."""

from __future__ import annotations

import json

import httpx
import pytest

pytest.importorskip("fastapi")

from ultron.server import ultron_brain as b  # noqa: E402

URL = "https://api.example.test/v1"


class _Resp:
    def __init__(self, code, lines=(), headers=None):
        self.status_code = code
        self.headers = headers or {}
        self._lines = list(lines)
        self.request = httpx.Request("POST", URL)

    def raise_for_status(self):
        if self.status_code >= 400:
            raise httpx.HTTPStatusError(
                "fail", request=self.request, response=httpx.Response(self.status_code)
            )

    def iter_lines(self):
        yield from self._lines


class _Stream:
    def __init__(self, resp, seen, body):
        self.resp = resp
        seen.append(body)

    def __enter__(self):
        return self.resp

    def __exit__(self, *a):
        return False


def _ok(text):
    chunk = {"choices": [{"delta": {"content": text}}]}
    return _Resp(200, [f"data: {json.dumps(chunk)}", "data: [DONE]"])


@pytest.fixture
def provider(monkeypatch):
    monkeypatch.setenv("ULTRON_PROVIDER", "custom")
    monkeypatch.setenv("ULTRON_API_BASE", URL)
    monkeypatch.setenv("ULTRON_API_KEY", "test")
    monkeypatch.setattr(b.time, "sleep", lambda s: None)
    b._LAST_FAIL["why"] = ""


def _run(monkeypatch, responses, model="m1"):
    seen: list[dict] = []
    queue = list(responses)

    def stream(method, url, json=None, headers=None, timeout=None):
        seen.append({"timeout": timeout})
        return _Stream(queue.pop(0), seen, json)

    monkeypatch.setattr(b.httpx, "stream", stream)
    gen = b._chat_stream([{"role": "user", "content": "selam"}], model=model)
    out = []
    try:
        while True:
            out.append(next(gen))
    except StopIteration as stop:
        return "".join(out), stop.value, seen


def test_rate_limit_is_retried(provider, monkeypatch):
    text, msg, seen = _run(
        monkeypatch, [_Resp(429, headers={"retry-after": "1"}), _ok("Merhaba")]
    )
    assert text == "Merhaba"
    assert msg["content"] == "Merhaba"


def test_rejected_tools_are_dropped(provider, monkeypatch):
    text, _msg, seen = _run(monkeypatch, [_Resp(400), _ok("Tamam")])
    bodies = [s for s in seen if "messages" in s]
    assert "tools" in bodies[0] and "tools" not in bodies[1]
    assert text == "Tamam"


def test_local_model_gets_long_wait(monkeypatch):
    monkeypatch.delenv("ULTRON_BRAIN_READ_S", raising=False)
    assert b._read_s("http://127.0.0.1:8090/v1/chat/completions") == 180
    assert b._read_s("https://api.groq.com/openai/v1/chat/completions") == 20
    monkeypatch.setenv("ULTRON_BRAIN_READ_S", "45")
    assert b._read_s("https://api.groq.com/openai/v1/chat/completions") == 45


def test_bad_key_is_explained_in_turkish(provider, monkeypatch):
    monkeypatch.setenv("ULTRON_LANG", "tr-TR")
    monkeypatch.setattr(
        b, "_local", lambda m: (_ for _ in ()).throw(httpx.ConnectError("no ollama"))
    )
    with pytest.raises(httpx.HTTPStatusError):
        _run(monkeypatch, [_Resp(401)])
    assert b._LAST_FAIL["why"] == "key"
    assert "API anahtarı" in b.fail_text()


def test_local_provider_does_not_fall_to_ollama(monkeypatch):
    monkeypatch.setenv("ULTRON_PROVIDER", "custom")
    monkeypatch.setenv("ULTRON_API_BASE", "http://127.0.0.1:8090/v1")
    called = []
    monkeypatch.setattr(b, "_local", lambda m: called.append(1))
    with pytest.raises(httpx.HTTPStatusError):
        _run(monkeypatch, [_Resp(500)])
    assert not called
    assert b._LAST_FAIL["why"] == "server"


def test_one_system_message_first():
    msgs = [
        {"role": "system", "content": "A"},
        {"role": "system", "content": "B"},
        {"role": "user", "content": "selam"},
        {"role": "system", "content": "C"},
    ]
    out = b.one_system(msgs)
    assert [m["role"] for m in out] == ["system", "user"]
    assert out[0]["content"] == "A\n\nB\n\nC"
    plain = [{"role": "system", "content": "A"}, {"role": "user", "content": "x"}]
    assert b.one_system(plain) is plain


def test_provider_gets_one_system_message(provider, monkeypatch):
    _text, _msg, seen = _run(monkeypatch, [_ok("Merhaba")])
    body = next(s for s in seen if "messages" in s)
    assert [m["role"] for m in body["messages"]] == ["user"]


def test_plain_chat_sends_one_system_message(provider, monkeypatch):
    sent = {}

    def post(url, json=None, headers=None, timeout=None):
        sent.update(json)
        r = httpx.Response(200, json={"choices": [{"message": {"content": "Tamam"}}]})
        r.request = httpx.Request("POST", url)
        return r

    monkeypatch.setattr(b.httpx, "post", post)
    convo = [
        {"role": "system", "content": "A"},
        {"role": "user", "content": "selam"},
        {"role": "system", "content": "B"},
    ]
    assert b._chat(convo, tools=False)["content"] == "Tamam"
    assert [m["role"] for m in sent["messages"]] == ["system", "user"]
