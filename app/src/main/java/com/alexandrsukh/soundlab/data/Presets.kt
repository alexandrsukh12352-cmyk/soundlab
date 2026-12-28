package com.alexandrsukh.soundlab.data

/** Встроенная библиотека пресетов SoundLab. */
object Presets {

    private fun p(
        id: String,
        name: String,
        category: String,
        gains: List<Float>,
        bassBoost: Float = 0f,
        virtualizer: Float = 0f,
        loudness: Float = 0f,
        description: String = ""
    ) = Preset(id, name, category, gains, bassBoost, virtualizer, loudness, description, builtin = true)

    // Порядок полос: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Гц
    val builtin: List<Preset> = listOf(
        p("flat", "Ровный", "Базовые", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), description = "Без изменений"),
        p("hifi", "Hi-Fi", "Базовые", listOf(1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 2f), description = "Мягкий V-образный баланс"),
        p("loudspeaker", "Прокачка динамика", "Спец", listOf(3f, 4f, 3f, 1f, 0f, 1f, 2f, 3f, 3f, 2f), bassBoost = 0.15f, loudness = 0.45f, description = "Для встроенного динамика телефона"),
        p("speaker_boost", "Прокачка колонки", "Спец", listOf(12f, 12f, 10f, 5f, 1f, 0f, 0f, 1f, 3f, 3f), bassBoost = 0.8f, virtualizer = 0f, loudness = 0.35f, description = "Bluetooth-колонка: усиленный бас, Virtualizer выключен"),
        p("speaker_maxbass", "Колонка: Макс бас", "Спец", listOf(12f, 12f, 12f, 8f, 3f, 0f, 0f, 1f, 2f, 2f), bassBoost = 1f, virtualizer = 0f, loudness = 0.45f, description = "Экстрим-бас для колонки (если хрипит — убавь громкость)"),
        p("bass_clear", "Басы + чёткость", "Спец", listOf(10f, 10f, 7f, 3f, 0f, 0f, 1f, 2f, 4f, 4f), bassBoost = 0.6f, virtualizer = 0f, loudness = 0.3f, description = "Много баса, высокие не задавлены"),

        p("rock", "Рок", "Рок/Метал", listOf(4f, 3f, 2f, 0f, -1f, -1f, 0f, 2f, 3f, 3f)),
        p("metal", "Метал", "Рок/Метал", listOf(5f, 4f, 3f, 0f, -2f, -2f, -1f, 2f, 4f, 5f)),
        p("punk", "Панк", "Рок/Метал", listOf(4f, 3f, 2f, 1f, 0f, 1f, 2f, 3f, 4f, 4f)),
        p("grunge", "Гранж", "Рок/Метал", listOf(4f, 3f, 1f, -1f, -2f, -1f, 1f, 2f, 3f, 2f)),
        p("metalcore", "Металкор", "Рок/Метал", listOf(5f, 4f, 2f, 0f, -2f, -1f, 0f, 2f, 4f, 5f)),
        p("alternative", "Альтернатива", "Рок/Метал", listOf(3f, 2f, 0f, -1f, 0f, 1f, 2f, 2f, 2f, 1f)),
        p("indie", "Инди", "Рок/Метал", listOf(2f, 1f, 0f, 1f, 1f, 1f, 2f, 2f, 1f, 1f)),

        p("pop", "Поп", "Поп", listOf(2f, 1f, 0f, 0f, 1f, 2f, 2f, 2f, 1f, 0f)),
        p("dance", "Дэнс", "Электроника", listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 3f)),
        p("electronic", "Электроника", "Электроника", listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 4f)),
        p("techno", "Техно", "Электроника", listOf(5f, 4f, 2f, 0f, -1f, 0f, 1f, 2f, 3f, 3f)),
        p("trance", "Транс", "Электроника", listOf(4f, 3f, 2f, 0f, -1f, 0f, 1f, 2f, 3f, 4f)),
        p("ambient", "Эмбиент", "Лаунж", listOf(2f, 1f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 0f)),
        p("lofi", "Lo-Fi", "Лаунж", listOf(3f, 2f, 0f, -1f, -2f, -1f, 0f, 1f, 0f, -1f)),

        p("hiphop", "Хип-хоп", "Хип-хоп", listOf(6f, 5f, 3f, 0f, -1f, 0f, 1f, 2f, 2f, 1f)),
        p("reggae", "Регги", "Хип-хоп", listOf(4f, 3f, 1f, 0f, 0f, 1f, 2f, 2f, 1f, 0f)),

        p("bass", "Басы", "Басы", listOf(8f, 6f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f), bassBoost = 0.4f),
        p("deepbass", "Глубокий бас", "Басы", listOf(9f, 7f, 4f, 1f, 0f, 0f, 0f, 0f, 0f, 0f), bassBoost = 0.6f),
        p("treble", "Высокие", "Басы", listOf(0f, 0f, 0f, 0f, 0f, 1f, 2f, 3f, 4f, 5f)),

        p("vocal", "Вокал", "Вокал", listOf(-2f, -1f, 0f, 1f, 2f, 3f, 3f, 2f, 1f, 0f)),
        p("podcast", "Подкаст/Речь", "Вокал", listOf(-3f, -2f, -1f, 0f, 2f, 3f, 3f, 2f, 1f, 0f)),

        p("night", "Ночь", "Ночь", listOf(-3f, -2f, -1f, 0f, 1f, 1f, 0f, -1f, -2f, -3f), description = "Тихое прослушивание без лишнего баса"),
        p("cinema", "Кино", "Кино", listOf(4f, 3f, 2f, 1f, 0f, 1f, 2f, 3f, 3f, 4f), bassBoost = 0.25f, virtualizer = 0.3f, loudness = 0.25f, description = "Для фильмов: объём и бас"),
        p("cinema_night", "Кино (тихо)", "Кино", listOf(-1f, -1f, 0f, 1f, 1f, 2f, 2f, 2f, 1f, 0f), description = "Фильмы ночью"),

        p("acoustic", "Акустика", "Акустика", listOf(1f, 1f, 0f, 1f, 1f, 2f, 2f, 2f, 2f, 1f)),
        p("classical", "Классика", "Классика", listOf(2f, 1f, 0f, 0f, 0f, 1f, 1f, 2f, 2f, 3f)),
        p("jazz", "Джаз", "Джаз/Блюз", listOf(2f, 1f, 0f, 1f, 1f, 1f, 2f, 3f, 3f, 2f)),
        p("blues", "Блюз", "Джаз/Блюз", listOf(3f, 2f, 1f, 0f, 0f, 1f, 2f, 2f, 2f, 1f)),
        p("retro80", "Ретро 80-е", "Ретро", listOf(3f, 2f, 1f, 0f, 0f, 1f, 2f, 3f, 3f, 2f)),
        p("oldschool", "Old School", "Ретро", listOf(3f, 2f, 1f, 0f, -1f, 0f, 1f, 2f, 2f, 1f)),
        p("country", "Кантри", "Акустика", listOf(2f, 1f, 0f, 1f, 1f, 1f, 2f, 2f, 2f, 1f)),

        p("nothing_rtings_autoeq", "Nothing Ear (a) · AutoEq Rtings", "AutoEq", listOf(-2.1f, -2.2f, -1.5f, -0.9f, 1.6f, 1.4f, 0.1f, -2.2f, 0.8f, 12f), description = "AutoEq (Rtings, B&K 5128) — к нейтральному звуку"),
        p("nothing_dhrme_autoeq", "Nothing Ear (a) · AutoEq DHRME", "AutoEq", listOf(-4.2f, -3.5f, -1.6f, 0.9f, -2.2f, 0.5f, -0.1f, 2.3f, 1.5f, 7.9f), description = "AutoEq (DHRME) — к нейтральному звуку"),
        p("jbl_tune770nc_anc_autoeq", "JBL Tune 770NC · AutoEq (ANC)", "AutoEq", listOf(6.9f, -2.5f, 2.3f, 2.4f, -0.6f, 0.4f, -3.8f, 1.6f, -1.1f, -11.8f), description = "AutoEq (Filk, ANC on) — к нейтральному звуку"),
        p("jbl_tune770nc_passive_autoeq", "JBL Tune 770NC · AutoEq (пассив)", "AutoEq", listOf(6.3f, 4.8f, 3.6f, 0.6f, -3.6f, -1.7f, -0.4f, 3.3f, -1.9f, -6f), description = "AutoEq (Filk, passive) — к нейтральному звуку"),

        p("dolby_clarity", "Dolby + Чёткость", "С Dolby", listOf(0f, 0f, 0f, 1f, 1f, 2f, 3f, 3f, 2f, 1f), description = "Лёгкая коррекция поверх включённого Dolby Atmos"),
        p("dolby_bass", "Dolby + Бас", "С Dolby", listOf(4f, 3f, 2f, 0f, 0f, 0f, 0f, 1f, 2f, 2f), bassBoost = 0.2f, description = "Добавка баса поверх Dolby Atmos"),
        p("dolby_cinema", "Dolby + Кино", "С Dolby", listOf(2f, 2f, 1f, 0f, 0f, 1f, 1f, 2f, 2f, 2f), virtualizer = 0.15f, description = "Кино поверх Dolby Atmos")
    )

    val categories: List<String> get() = builtin.map { it.category }.distinct()

    fun byId(id: String): Preset? = builtin.firstOrNull { it.id == id }
}
