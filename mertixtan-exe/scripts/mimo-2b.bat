@echo off
chcp 65001 >nul
title Open Mertixtan - mimo-2b
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0mimo.ps1" -Boyut 2b %*
if errorlevel 1 (
  echo.
  echo Bir hata oldu. Yukaridaki kirmizi mesaja bakin; tekrar calistirmak guvenlidir.
)
pause
