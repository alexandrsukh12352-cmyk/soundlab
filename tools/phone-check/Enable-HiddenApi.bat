@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not exist "platform-tools\adb.exe" (
  echo Put this file into the SoundLab-PhoneCheck folder ^(next to PhoneCheck.bat^) and run again.
  pause
  exit /b 1
)
echo Enabling hidden API access for the speaker probe (temporary, reversible)...
"platform-tools\adb.exe" shell settings put global hidden_api_policy 1
"platform-tools\adb.exe" shell settings put global hidden_api_policy_pre_p_apps 1
"platform-tools\adb.exe" shell settings put global hidden_api_policy_p_apps 1
echo Restarting SoundLab...
"platform-tools\adb.exe" shell am force-stop com.alexandrsukh.soundlab
echo.
echo Done. Reopen SoundLab and run the speaker probe.
echo To revert, run Disable-HiddenApi.bat.
pause
