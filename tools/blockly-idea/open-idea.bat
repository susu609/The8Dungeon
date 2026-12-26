@echo off
rem Installs the Blockly plugin into IntelliJ IDEA and opens the mod there.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0open-idea.ps1"
if errorlevel 1 pause
