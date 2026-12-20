"""Open Mertixtan: keyboard and mouse access levels and the password switch."""

from __future__ import annotations

import pytest

from ultron.server import pc_access


@pytest.fixture(autouse=True)
def _tmp_file(tmp_path, monkeypatch):
    monkeypatch.setattr(pc_access, "FILE", tmp_path / "pc_access.json")
    monkeypatch.delenv("ULTRON_PC_ACCESS", raising=False)
    monkeypatch.delenv("ULTRON_ALLOW_PASSWORDS", raising=False)


def test_defaults_full_and_no_passwords():
    assert pc_access.get() == {"level": "full", "passwords": False}


def test_off_blocks_reading_and_acting():
    pc_access.put("off")
    assert pc_access.gate("desktop_elements", {})
    assert pc_access.gate("desktop_click", {"name": "OK"})
    assert pc_access.gate("open_app", {"name": "x"}) is None  # not keyboard/mouse


def test_watch_reads_but_never_acts():
    pc_access.put("watch")
    assert pc_access.gate("desktop_elements", {}) is None
    for tool in ("desktop_click", "desktop_type", "desktop_keys", "desktop_point"):
        assert pc_access.gate(tool, {})


def test_ask_needs_a_yes(monkeypatch):
    pc_access.put("ask")
    monkeypatch.setattr(pc_access, "confirm", lambda q: False)
    assert pc_access.gate("desktop_type", {"text": "hi"}).startswith(pc_access.DENIED)
    monkeypatch.setattr(pc_access, "confirm", lambda q: True)
    assert pc_access.gate("desktop_type", {"text": "hi"}) is None


def test_full_acts():
    pc_access.put("full")
    assert pc_access.gate("desktop_click", {"name": "OK"}) is None


def test_passwords_off_never_asks(monkeypatch):
    asked = []
    monkeypatch.setattr(pc_access, "confirm", lambda q: asked.append(q) or True)
    assert pc_access.ask_password("Login / Password") is None
    assert not asked


def test_bad_level_refused():
    with pytest.raises(ValueError):
        pc_access.put("everything")


def test_prompt_note_mentions_placeholder_only_when_allowed():
    assert "[PASSWORD]" not in pc_access.prompt_note()
    pc_access.put(passwords=True)
    assert "[PASSWORD]" in pc_access.prompt_note()
