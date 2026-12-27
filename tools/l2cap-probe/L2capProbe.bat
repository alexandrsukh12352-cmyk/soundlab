@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist "platform-tools\adb.exe" (
  echo Put this bat, l2cap_probe.dex and Send-Log-ToGitHub.ps1 into the SoundLab-PhoneCheck folder ^(next to adb^).
  pause
  exit /b 1
)
if not exist "l2cap_probe.dex" (
  echo l2cap_probe.dex not found next to this bat.
  pause
  exit /b 1
)
echo Pushing dex to the phone...
"platform-tools\adb.exe" push "l2cap_probe.dex" /data/local/tmp/l2cap_probe.dex
echo Running L2CAP probe (PSM 0x1001..0x1033). Wait ~1 minute...
"platform-tools\adb.exe" shell "CLASSPATH=/data/local/tmp/l2cap_probe.dex app_process /system/bin L2capProbe" > "%~dp0l2cap_probe_log.txt" 2>&1
type "%~dp0l2cap_probe_log.txt"
echo.
echo Log saved: %~dp0l2cap_probe_log.txt
if exist "gh_token.txt" (
  if exist "Send-Log-ToGitHub.ps1" (
    echo Sending log to GitHub Issues...
    powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Send-Log-ToGitHub.ps1"
  )
) else (
  echo Tip: create gh_token.txt ^(fine-grained token, Issues: Read and write^) to auto-send logs to GitHub.
)
pause
