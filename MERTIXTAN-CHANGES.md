# Open Mertixtan changes

Open Mertixtan is based on [Open Ultron](https://github.com/codeWithNitish01/OpenUltron)
by Nitish, commit `3fd7ad9`, under the Apache License 2.0. Mertixtan Studios changed
or added these files (the full diff is in `mertixtan-exe/scripts/mertixtan.patch`):

Changed:
- `src/ultron/server/ultron_brain.py`: name Mertixtan, Turkish replies, automatic Pilot
  for PC tasks (`ULTRON_AUTO_PILOT`), keyboard/mouse access gate, `/v1/ultron/pc-access`,
  retry on rate limits, a longer wait for models on this PC, and clear Turkish error messages.
- `src/ultron/server/desktop_control.py`: password typing only through a masked box the user fills in.
- `src/ultron/server/pilot_mode.py`: Turkish messages and error reasons, access levels, longer read timeout for local models.
- `src/ultron/ultron_desktop.py`: Turkish speech recognition, the "Mertixtan" wake word,
  Pilot bar (mic, typing, short reply text), blue orb, Mertixtan tray menu.
- `src/ultron/pilot_pill.py`: blue accent.
- `frontend/index.html`, `frontend/src/pages/UltronPage.tsx`, `frontend/src/components/VisionMode.tsx`,
  `frontend/src/components/UltronTour.tsx`, `frontend/src/lib/neuralSphere.ts`: Mertixtan name,
  blue theme, Turkish labels, an About card in place of the support section, settings for
  keyboard/mouse access, hand gestures and features.
- `tests/test_desktop_widget_dpi.py`, `tests/server/test_ultron_reply_events.py`: updated for the changes.

Added:
- `src/ultron/server/pc_access.py`: access levels Off / Watch only / Ask every step / Full,
  and the password permission (off by default, asked every time, never logged).
- `frontend/src/lib/gestures.ts`: editable hand gesture rules.
- `tests/test_pc_access.py`, `tests/server/test_brain_failures.py`.
- `android/`: the Open Mertixtan phone app (Kotlin, no dependencies): Turkish chat with Gemini, Groq or your own
  OpenAI-compatible server, speech in through the system's own recognizer, speech out through Android's voice.
  Pilot (the phone version of the Windows Pilot) uses the Android accessibility service, which the user turns on
  by hand; the microphone permission is asked only when the mic button is pressed.
- `mertixtan-exe/`: the Windows launcher (Mertixtan.exe) and its install, settings and MIMO scripts.

Removed from this repository: the upstream GitHub workflows, funding and code owner files,
and `desktop/src-tauri/binaries/ollama-aarch64-apple-darwin` (77 MB, only for the macOS desktop build).
