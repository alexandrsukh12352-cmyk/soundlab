@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo Installing SoundLab via ADB (adb install -r app-release.apk)...
echo Confirm the install dialog on the phone if it appears.
echo On Xiaomi also enable: Developer options - Install via USB.
"platform-tools\adb.exe" install -r "app-release.apk"
pause
