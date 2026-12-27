@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist "platform-tools\adb.exe" (
  echo Put this file into the SoundLab-PhoneCheck folder ^(next to PhoneCheck.bat^) and run again.
  pause
  exit /b 1
)
echo Reverting hidden API access to default...
"platform-tools\adb.exe" shell settings delete global hidden_api_policy
"platform-tools\adb.exe" shell settings delete global hidden_api_policy_pre_p_apps
"platform-tools\adb.exe" shell settings delete global hidden_api_policy_p_apps
"platform-tools\adb.exe" shell am force-stop com.alexandrsukh.soundlab
echo Done.
pause
