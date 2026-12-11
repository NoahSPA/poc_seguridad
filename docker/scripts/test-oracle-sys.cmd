@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0test-oracle-sys.ps1" %*