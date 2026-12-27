package com.alexandrsukh.soundlab.data

/**
 * Профиль устройства: какой пресет автоматически применять, когда телефон подключён к этому устройству.
 * keywords — подстроки имени устройства (productName в AudioManager), регистр не важен.
 */
data class DeviceProfile(
    val id: String,
    val name: String,
    val keywords: List<String> = emptyList(),
    val presetId: String = "flat",
    val autoApply: Boolean = true,
    val builtin: Boolean = false,
    val description: String = ""
)

object DeviceProfiles {
    const val PHONE_SPEAKER = "phone_speaker"
    const val WIRED = "wired"
    const val GENERIC_BT = "generic_bt"
    const val XIAOMI_SPEAKER = "xiaomi_speaker"
    const val NOTHING_EAR = "nothing_ear"
    const val PROJECTOR = "projector"

    val builtin: List<DeviceProfile> = listOf(
        DeviceProfile(
            PHONE_SPEAKER, "Redmi Note 13 Pro+ (динамик)", emptyList(), "loudspeaker", true, true,
            "Встроенный динамик телефона"
        ),
        DeviceProfile(
            WIRED, "Проводные наушники / AUX", emptyList(), "rock", true, true,
            "Проводной, USB и AUX-выход"
        ),
        DeviceProfile(
            XIAOMI_SPEAKER, "Xiaomi Speaker 40WT", listOf("xiaomi", "40wt", "mi portable", "mi speaker"), "speaker_boost", true, true,
            "Bluetooth-колонка"
        ),
        DeviceProfile(
            NOTHING_EAR, "Nothing Ear (a)", listOf("nothing", "ear"), "hifi", true, true,
            "Bluetooth TWS-наушники"
        ),
        DeviceProfile(
            PROJECTOR, "Проектор (кино)", listOf("projector", "проектор", "xgimi", "benq", "epson", "hisense", "jmgo", "viewsonic", "optoma"), "cinema", true, true,
            "Колонка проектора — пресет «Кино»"
        ),
        DeviceProfile(
            GENERIC_BT, "Bluetooth-устройство", emptyList(), "pop", true, true,
            "Любое другое Bluetooth-устройство"
        )
    )
}
