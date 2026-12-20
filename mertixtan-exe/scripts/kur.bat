@echo off
chcp 65001 >nul
title Open Mertixtan - kur
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0kur.ps1" %*
if errorlevel 1 (
  echo.
  echo Bir hata oldu. Yukaridaki kirmizi mesaja bakin; tekrar calistirmak guvenlidir.
)
pause
