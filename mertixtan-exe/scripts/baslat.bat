@echo off
if not exist "%USERPROFILE%\OpenUltron\.venv\Scripts\pythonw.exe" (
  echo Mertixtan kurulu degil. Once "Kur / Guncelle" calistirin.
  pause
  exit /b 1
)
cd /d "%USERPROFILE%\OpenUltron"
start "" ".venv\Scripts\pythonw.exe" -m ultron.ultron_desktop --open
