# ruff: noqa: E501  (user-facing messages, kept whole for translation)
"""Open Mertixtan: how far the assistant may use your keyboard and mouse.

Levels (Settings > Keyboard and mouse, or ULTRON_PC_ACCESS):
  off   - no reading the screen, no clicks, no typing, no keys
  watch - it may read what is on screen, but never click, type or press keys
  ask   - every click, typing and key press waits for a Yes in a Windows dialog
  full  - it acts by itself (risky clicks and keys still wait for your yes)

Passwords are a separate switch, off by default. Even when on, the model never
sees a password: a private box on this PC asks you for it, every time, and it is
typed straight into the field. It is never logged or shown in a reply.
"""

from __future__ import annotations

import json
import logging
import os
import sys
import threading
from pathlib import Path
from typing import Any

logger = logging.getLogger(__name__)

LEVELS = ("off", "watch", "ask", "full")
FILE = Path.home() / ".openjarvis" / "pc_access.json"
READ_TOOLS = {"desktop_elements"}
ACT_TOOLS = {"desktop_click", "desktop_point", "desktop_type", "desktop_keys"}
DENIED = "The user did not allow this step"  # Pilot stops on this
_DIALOG = threading.Lock()  # one question on screen at a time


def _tr() -> bool:
    return os.environ.get("ULTRON_LANG", "").lower().startswith("tr")


def get() -> dict[str, Any]:
    """The current level and password switch (file first, then the environment)."""
    level = os.environ.get("ULTRON_PC_ACCESS", "full").strip().lower()
    passwords = os.environ.get("ULTRON_ALLOW_PASSWORDS", "0") == "1"
    try:
        saved = json.loads(FILE.read_text(encoding="utf-8"))
        level = str(saved.get("level", level)).lower()
        passwords = bool(saved.get("passwords", passwords))
    except (OSError, ValueError, AttributeError):
        pass
    if level not in LEVELS:
        level = "full"
    return {"level": level, "passwords": passwords}


def put(level: str | None = None, passwords: bool | None = None) -> dict[str, Any]:
    now = get()
    if level is not None:
        if level not in LEVELS:
            raise ValueError(f"level must be one of {LEVELS}")
        now["level"] = level
    if passwords is not None:
        now["passwords"] = bool(passwords)
    FILE.parent.mkdir(parents=True, exist_ok=True)
    FILE.write_text(json.dumps(now), encoding="utf-8")
    return now


def _describe(name: str, args: dict[str, Any]) -> str:
    app = args.get("app") or ("etkin pencere" if _tr() else "the active window")
    target = (
        args.get("name")
        or args.get("target")
        or (f"#{args['id']}" if args.get("id") is not None else "")
    )
    if name == "desktop_click":
        return (
            f"{app} içinde “{target}” öğesine tıklansın mı?"
            if _tr()
            else f"Click “{target}” in {app}?"
        )
    if name == "desktop_point":
        return (
            f"{app} içinde “{target}” görünen yere tıklansın mı?"
            if _tr()
            else f"Click what looks like “{target}” in {app}?"
        )
    if name == "desktop_type":
        text = str(args.get("text", ""))[:80]
        return (
            f"{app} içine şu yazılsın mı?\n\n{text}"
            if _tr()
            else f"Type this into {app}?\n\n{text}"
        )
    if name == "desktop_keys":
        return (
            f"{app} içinde {args.get('keys', '')} tuşlarına basılsın mı?"
            if _tr()
            else f"Press {args.get('keys', '')} in {app}?"
        )
    return name


def confirm(question: str) -> bool:
    """A Yes/No box on top of everything; No is the default button. False off Windows."""
    if sys.platform != "win32":
        return False
    import ctypes

    title = "Mertixtan - izin" if _tr() else "Mertixtan - permission"
    # MB_YESNO | MB_ICONQUESTION | MB_DEFBUTTON2 | MB_SYSTEMMODAL | MB_SETFOREGROUND | MB_TOPMOST
    flags = 0x4 | 0x20 | 0x100 | 0x1000 | 0x10000 | 0x40000
    with _DIALOG:
        return (
            ctypes.windll.user32.MessageBoxW(None, question, title, flags) == 6
        )  # IDYES


def gate(name: str, args: dict[str, Any]) -> str | None:
    """None when the tool may run now; else the reason it may not."""
    if name not in READ_TOOLS and name not in ACT_TOOLS:
        return None
    level = get()["level"]
    if level == "off":
        return (
            "Klavye ve fare erişimi kapalı. Ayarlar > Klavye ve fare bölümünden açabilirsin."
            if _tr()
            else "Keyboard and mouse access is off. Turn it on in Settings > Keyboard and mouse."
        )
    if name in READ_TOOLS:
        return None
    if level == "watch":
        return (
            "Erişim seviyesi 'Yalnızca izle': ekranı okuyabilirim ama tıklayamam, yazamam."
            if _tr()
            else "Access is 'watch only': I can read the screen but not click or type."
        )
    if level == "ask" and not confirm(_describe(name, args)):
        return DENIED + (
            " (kullanıcı Hayır dedi), bu yüzden durdum." if _tr() else ", so I stopped."
        )
    return None


def ask_password(where: str) -> str | None:
    """Ask the user, on this PC only, for a password to type into `where`.

    Returns None when passwords are switched off, the user cancels, or this is not Windows.
    """
    if not get()["passwords"] or sys.platform != "win32":
        return None
    question = (
        f"Mertixtan şu alana bir şifre yazmak istiyor:\n{where}\n\nİzin veriyor musun?"
        if _tr()
        else f"Mertixtan wants to type a password into:\n{where}\n\nAllow it?"
    )
    if not confirm(question):
        return None
    out: list[str | None] = [None]

    def box() -> None:
        import tkinter as tk

        root = tk.Tk()
        root.title("Mertixtan - şifre" if _tr() else "Mertixtan - password")
        root.attributes("-topmost", True)
        root.resizable(False, False)
        tk.Label(
            root,
            text=(
                f"{where}\nŞifreyi yaz (Mertixtan'ın modeli bunu görmez):"
                if _tr()
                else f"{where}\nType the password (Mertixtan's model never sees it):"
            ),
            justify="left",
            padx=12,
            pady=8,
        ).pack(anchor="w")
        entry = tk.Entry(root, show="•", width=36)
        entry.pack(padx=12, pady=(0, 8))

        def ok(_e: object = None) -> None:
            out[0] = entry.get()
            root.destroy()

        row = tk.Frame(root)
        row.pack(pady=(0, 10))
        tk.Button(row, text="Yaz" if _tr() else "Type", width=10, command=ok).pack(
            side="left", padx=4
        )
        tk.Button(
            row, text="Vazgeç" if _tr() else "Cancel", width=10, command=root.destroy
        ).pack(side="left", padx=4)
        entry.bind("<Return>", ok)
        entry.bind("<Escape>", lambda _e: root.destroy())
        root.after(50, entry.focus_force)
        root.mainloop()

    with _DIALOG:
        try:
            box()
        except Exception:
            logger.warning("Password box failed", exc_info=False)
            return None
    return out[0] or None


def prompt_note() -> str:
    """The line for the models: what they may do with the keyboard and mouse."""
    now = get()
    note = {
        "off": " Keyboard and mouse access is OFF: do not try to read the screen, click or type.",
        "watch": " Keyboard and mouse access is WATCH ONLY: you may read the screen but never click, type or press keys.",
        "ask": " Each click, typing and key press is shown to the user for a Yes first.",
        "full": "",
    }[now["level"]]
    if now["passwords"]:
        note += (
            ' To fill a password field, focus it and use type with the text "[PASSWORD]" exactly;'
            " the user types the real password in a private box. Never ask for or repeat a password."
        )
    return note
