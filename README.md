# SoundLab

Гибкое управление звуком для Android: системный эквалайзер, плеер с DSP-эквалайзером (работает и через Bluetooth), профили устройств (Redmi Note 13 Pro+, Xiaomi Speaker 40WT, Nothing Ear (a), проектор) и библиотека пресетов (рок, панк, гранж, метал, кино, ночь, бас, вокал и др.).

## Возможности

- **Системный эквалайзер** (`android.media.audiofx` на глобальной сессии 0):
  - 10-полосная кривая (31 Гц … 16 кГц) с плавной интерполяцией на аппаратные полосы телефона;
  - Bass Boost, Virtualizer, Loudness Enhancer;
  - действует на звук **всех приложений** для встроенного динамика и проводного выхода (наушники/AUX/USB).
- **Плеер с DSP** (Media3 ExoPlayer + собственный `AudioProcessor`):
  - 10-полосный параметрический эквалайзер (биквадратные фильтры RBJ) + preamp + лимитер;
  - обрабатывает PCM до вывода, поэтому работает **и через Bluetooth** (колонка, TWS-наушники).
- **Профили устройств**: автоопределение текущего выхода (AudioManager), автоприменение пресета при подключении устройства по ключевым словам имени (например, «projector» → пресет «Кино»).
- **Пресеты**: 30+ встроенных (Рок, Метал, Панк, Гранж, Металкор, Хип-хоп, Электроника, Кино, Кино (тихо), Ночь, Вокал, Подкаст, Басы, Глубокий бас, Прокачка динамика, Прокачка колонки и др.) + создание и удаление своих.
- **OTA-обновления**: приложение проверяет GitHub Releases и само скачивает/устанавливает новый APK.
- **Тёмная тема**, Material 3, Jetpack Compose.

## Важное про Bluetooth (проверено на Redmi Note 13 Pro+, HyperOS 3, Android 16)

- `dumpsys media.audio_flinger` показал: на этом телефоне цепочка эффектов сессии 0 (наш Equalizer / Dynamic Bass Boost / Virtualizer / Loudness Enhancer, Dolby DAP, MiSound) подключена к потоку `AudioOut_*` типа MIXER с устройством `AUDIO_DEVICE_OUT_BLUETOOTH_A2DP` — то есть системный EQ из приложения применяется и к Bluetooth-выходу.
- На части других прошивок/устройств Bluetooth идёт мимо системного эквалайзера — тогда для BT работает **только наш плеер с DSP**.
- Встроенные эффекты HyperOS на этом телефоне: `effect_implementer=dolby`, Dolby DAP включён, MiSound выключен (`isDolby=true`, `isMiSound=false`).
- Активные кодеки: колонка `Xiaomi Speaker-6823` — LHDC_V3; `Nothing Ear (a)` — LDAC.
- Если проектор/колонка подключены **проводом** — системный EQ работает для любых видео и приложений; если фильм играет сам проектор (флешка/HDMI/приставка) — телефон в звуке не участвует.

## Сборка

Требуется JDK 17 и Android SDK (platform 35, build-tools 35.0.0).

```bash
./gradlew assembleDebug      # debug APK
./gradlew assembleRelease    # release APK (нужен keystore.properties или env-переменные)
```

Release-подпись: `keystore.properties` в корне (в git не коммитится) или переменные окружения `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Релизы и OTA

- Репозиторий: `alexandrsukh12352-cmyk/soundlab`.
- GitHub Actions (`Android Release`) собирает подписанный release APK по тегу `v*` и прикрепляет его к GitHub Release.
- Приложение (`Настройки → Обновления`) запрашивает `releases/latest`, сравнивает версию и устанавливает APK через `PackageInstaller`.
- Для установки обновления нужно один раз разрешить SoundLab «Установку неизвестных приложений».

## Структура

```
app/src/main/java/com/alexandrsukh/soundlab/
  data/      Preset, Presets, DeviceProfile, DeviceProfiles, SettingsStore
  audio/     SystemEqualizer, DspAudioProcessor, Biquad, AudioPlayerManager, DeviceMonitor
  ota/       Updater, InstallResultReceiver
  ui/        AppViewModel, Components, theme/, screens/ (Home, SystemEq, Presets, Player, Devices, Settings)
```
