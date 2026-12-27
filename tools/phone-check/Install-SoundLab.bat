@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo Установка SoundLab на телефон (adb install -r app-release.apk)...
echo На телефоне может появиться запрос подтверждения установки — разреши.
echo На Xiaomi также нужно: Для разработчиков -> Установка через USB (вкл).
"platform-tools\adb.exe" install -r "app-release.apk"
pause
