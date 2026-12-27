# SoundLab Phone Check — портативная диагностика Android-телефона через ADB (только чтение).
# Запуск: PhoneCheck.bat (или: powershell -NoProfile -ExecutionPolicy Bypass -File phone-check.ps1)
$ErrorActionPreference = "Continue"
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch {}
try { $OutputEncoding = [System.Text.Encoding]::UTF8 } catch {}

$adb = Join-Path $PSScriptRoot "platform-tools\adb.exe"
if (-not (Test-Path $adb)) {
    Write-Host "ОШИБКА: не найден $adb"
    Write-Host "Распакуй архив целиком (папка platform-tools и файлы рядом должны быть вместе)."
    Read-Host "Enter для выхода"
    exit 1
}

function Invoke-Adb {
    param([string[]]$A)
    $out = & $adb @A 2>&1 | Out-String
    return $out
}

function Mask-Mac {
    param([string]$Text)
    if ($null -eq $Text) { return "" }
    return ($Text -replace '(?i)\b([0-9a-f]{2}[:-]){5}[0-9a-f]{2}\b', 'XX:XX:XX:XX:XX:XX')
}

function Grep {
    param([string]$Text, [string]$Pattern)
    if ($null -eq $Text) { return "" }
    return ((($Text -split "`r?`n") | Where-Object { $_ -match $Pattern }) -join "`r`n")
}

Write-Host "=================================================="
Write-Host "  SoundLab Phone Check - диагностика телефона"
Write-Host "=================================================="
Write-Host ""
Write-Host "1) На телефоне включи: Настройки -> Для разработчиков -> Отладка по USB."
Write-Host "   (Если нет меню: Настройки -> О телефоне -> 7 раз нажми 'Версия HyperOS'.)"
Write-Host "2) Подключи телефон к этому ноутбуку по USB-кабелю (кабель должен передавать данные)."
Write-Host "3) На телефоне подтверди запрос 'Разрешить отладку по USB?'."
Write-Host ""

$deadline = (Get-Date).AddSeconds(180)
$lastMsg = ""
$ready = $false
$devLines = @()
while ((Get-Date) -lt $deadline) {
    $devOut = Invoke-Adb @("devices")
    $devLines = @($devOut -split "`r?`n" | Where-Object { $_ -match '^\S+\s+(device|unauthorized|offline|authorizing)' })
    if (@($devLines | Where-Object { $_ -match '\sdevice(\s|$)' }).Count -gt 0) { $ready = $true; break }
    if (@($devLines | Where-Object { $_ -match 'unauthorized' }).Count -gt 0) {
        $msg = "Телефон найден, но ждёт подтверждения: на экране телефона нажми 'Разрешить отладку по USB'."
    } else {
        $msg = "Жду телефон... (кабель подключён? отладка по USB включена?)"
    }
    if ($msg -ne $lastMsg) { Write-Host $msg; $lastMsg = $msg }
    Start-Sleep -Seconds 2
}
if (-not $ready) {
    Write-Host ""
    Write-Host "Телефон не найден за 3 минуты."
    Write-Host "Проверь: 1) кабель передаёт данные (не только зарядка); 2) в уведомлениях телефона выбери режим USB 'Передача файлов';"
    Write-Host "3) отладка по USB включена; 4) драйвер ADB (Windows обычно ставит сам; если в Диспетчере устройств есть неизвестное 'Android' - нужен драйвер)."
    Read-Host "Enter для выхода"
    exit 1
}

$serial = ((($devLines | Where-Object { $_ -match '\sdevice(\s|$)' } | Select-Object -First 1) -split '\s+')[0])
if ($serial) { $env:ANDROID_SERIAL = $serial }
Write-Host "Телефон найден ($serial). Снимаю диагностику (10-30 секунд)..."

$outDir = Join-Path $PSScriptRoot ("report-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
New-Item -ItemType Directory -Force $outDir | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding($true)  # UTF-8 with BOM: корректно открывается в любом просмотрщике Windows

function Save-File {
    param([string]$Name, [string]$Text)
    [IO.File]::WriteAllText((Join-Path $outDir $Name), (Mask-Mac $Text), $utf8)
}

$rawDevices = Invoke-Adb @("devices", "-l")
Save-File "01-devices.txt" $rawDevices

$getprop = Invoke-Adb @("shell", "getprop")
Save-File "02-getprop.txt" $getprop

$bt = Invoke-Adb @("shell", "dumpsys", "bluetooth_manager")
Save-File "03-bluetooth_manager.txt" $bt

$audio = Invoke-Adb @("shell", "dumpsys", "audio")
Save-File "04-audio.txt" $audio

$flinger = Invoke-Adb @("shell", "dumpsys", "media.audio_flinger")
Save-File "05-audio_flinger.txt" $flinger

$policy = Invoke-Adb @("shell", "dumpsys", "media.audio_policy")
Save-File "06-audio_policy.txt" $policy

$sSys = Invoke-Adb @("shell", "settings", "list", "system")
$sSec = Invoke-Adb @("shell", "settings", "list", "secure")
$sGlob = Invoke-Adb @("shell", "settings", "list", "global")
Save-File "07-settings_system.txt" $sSys
Save-File "08-settings_secure.txt" $sSec
Save-File "09-settings_global.txt" $sGlob

$packages = Invoke-Adb @("shell", "pm", "list", "packages", "-f")
Save-File "10-packages.txt" $packages

$appPkg = Invoke-Adb @("shell", "dumpsys", "package", "com.alexandrsukh.soundlab")
Save-File "11-soundlab_package.txt" $appPkg

function Get-Prop {
    param([string]$Name)
    $v = Invoke-Adb @("shell", "getprop", $Name)
    return $v.Trim()
}

$model = Get-Prop "ro.product.model"
$brand = Get-Prop "ro.product.brand"
$android = Get-Prop "ro.build.version.release"
$sdk = Get-Prop "ro.build.version.sdk"
$miui = Get-Prop "ro.miui.ui.version.name"
$hyper = Get-Prop "ro.mi.os.version.name"
$buildId = Get-Prop "ro.build.display.id"

$codecLines = Grep $bt '(?i)codec|a2dp|ldac|aptx|aac|sbc|bitrate|sample.?rate|bits.?per|active.?device|currently connected|connectionstate|BluetoothA2dp|mDevice'
$settingsSound = Grep ($sSys + "`r`n" + $sSec + "`r`n" + $sGlob) '(?i)sound|effect|equaliz|dolby|audio|headphone|bluetooth|codec|a2dp|volume'
$flingerFx = Grep $flinger '(?i)effect|equalizer|bassboost|virtualizer|loudness|a2dp|bluetooth|output thread|direct|offload|session'
$audioKey = Grep $audio '(?i)effect|equaliz|dolby|sound|a2dp|bluetooth|codec|output device|mDevice|routing'
$pkgsSound = Grep $packages '(?i)audio|sound|effect|equal|dolby|miui.*fx|dsp|headphone|earphone'

$summary = New-Object System.Text.StringBuilder
[void]$summary.AppendLine("SoundLab Phone Report")
[void]$summary.AppendLine("Дата: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== ТЕЛЕФОН ===")
[void]$summary.AppendLine("Бренд: $brand")
[void]$summary.AppendLine("Модель: $model")
[void]$summary.AppendLine("Android: $android (SDK $sdk)")
[void]$summary.AppendLine("HyperOS/MIUI: $hyper $miui (build $buildId)")
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== ADB DEVICES ===")
[void]$summary.AppendLine($rawDevices.Trim())
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== BLUETOOTH / КОДЕКИ (строки из dumpsys bluetooth_manager) ===")
[void]$summary.AppendLine($codecLines)
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== НАСТРОЙКИ ЗВУКА/ЭФФЕКТОВ (settings) ===")
[void]$summary.AppendLine($settingsSound)
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== ЭФФЕКТЫ AUDIO FLINGER ===")
[void]$summary.AppendLine($flingerFx)
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== AUDIO KEY LINES ===")
[void]$summary.AppendLine($audioKey)
[void]$summary.AppendLine("")
[void]$summary.AppendLine("=== ПАКЕТЫ, СВЯЗАННЫЕ СО ЗВУКОМ ===")
[void]$summary.AppendLine($pkgsSound)

Save-File "00-SUMMARY.txt" $summary.ToString()

$zipName = "soundlab-phone-report-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".zip"
$zipPath = Join-Path ([Environment]::GetFolderPath("Desktop")) $zipName
try {
    Compress-Archive -Path (Join-Path $outDir "*") -DestinationPath $zipPath -Force
} catch {
    $zipPath = Join-Path $PSScriptRoot $zipName
    Compress-Archive -Path (Join-Path $outDir "*") -DestinationPath $zipPath -Force
}

Write-Host ""
Write-Host "ГОТОВО!"
Write-Host "Отчёт: $zipPath"
Write-Host "Пришли этот zip-файл в чат."
try { Start-Process explorer.exe "/select,$zipPath" } catch {}
Read-Host "Enter для выхода"
