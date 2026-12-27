$ErrorActionPreference = "Stop"
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch {}
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
$tokenFile = Join-Path $dir "gh_token.txt"
$logFile = Join-Path $dir "l2cap_probe_log.txt"
if (-not (Test-Path $tokenFile)) { Write-Host "gh_token.txt not found next to the bat"; exit 1 }
if (-not (Test-Path $logFile)) { Write-Host "l2cap_probe_log.txt not found"; exit 1 }
$token = ([IO.File]::ReadAllText($tokenFile)).Trim()
$log = [IO.File]::ReadAllText($logFile, [System.Text.Encoding]::UTF8)
# Hide MAC addresses before publishing a public GitHub issue
$log = [regex]::Replace($log, '(?i)([0-9a-f]{2}[:-]){5}[0-9a-f]{2}', 'XX:XX:XX:XX:XX:XX')
$fence = '```'
$bodyText = $fence + "`n" + $log + "`n" + $fence
$title = "L2CAP probe log " + (Get-Date -Format "dd.MM HH:mm")
$payload = @{ title = $title; body = $bodyText } | ConvertTo-Json -Depth 3 -Compress
$bytes = [System.Text.Encoding]::UTF8.GetBytes($payload)
$headers = @{
    Authorization = "Bearer $token"
    Accept = "application/vnd.github+json"
    "User-Agent" = "SoundLab-DeskTool"
}
$resp = Invoke-RestMethod -Uri "https://api.github.com/repos/alexandrsukh12352-cmyk/soundlab/issues" -Method Post -Headers $headers -Body $bytes -ContentType "application/json; charset=utf-8"
Write-Host ("Sent to GitHub: " + $resp.html_url)
