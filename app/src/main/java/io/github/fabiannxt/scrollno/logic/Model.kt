package io.github.fabiannxt.scrollno.logic

/** Die Apps, die ScrollNo beobachtet. Alle anderen Apps werden vom System gar nicht erst gemeldet. */
enum class TargetApp(val packageName: String, val label: String, val shortsLabel: String) {
    INSTAGRAM("com.instagram.android", "Instagram", "Reels"),
    YOUTUBE("com.google.android.youtube", "YouTube", "Shorts");

    companion object {
        fun fromPackage(pkg: CharSequence?): TargetApp? =
            if (pkg == null) null else entries.firstOrNull { it.packageName == pkg.toString() }
    }
}

/** Was passiert, wenn das Tageslimit erreicht ist. */
enum class HurdleMode { WAIT, SENTENCE, LOCK }

data class AppRules(
    val blockShortVideos: Boolean = true,
    val limitEnabled: Boolean = true,
    val dailyLimitMinutes: Int = 30,
)

data class Settings(
    val instagram: AppRules = AppRules(dailyLimitMinutes = 30),
    val youtube: AppRules = AppRules(dailyLimitMinutes = 45),
    val hurdle: HurdleMode = HurdleMode.WAIT,
    /** Wartezeit der Hürde „Warten“ in Sekunden. */
    val waitSeconds: Int = 120,
    /** So lange darf man nach geschaffter Hürde wieder rein (Minuten). */
    val grantMinutes: Int = 5,
    /** Satz für die Hürde „Satz abtippen“. */
    val sentence: String = DEFAULT_SENTENCE,
    /** Ab dieser Stunde beginnt ein neuer Tag (Zähler auf null). */
    val resetHour: Int = 4,
    /** Regeln nur nach einer Wartezeit änderbar (Schutz vor spontanem Lockern). Standard: aus. */
    val lockRules: Boolean = false,
    /**
     * Startseite von Instagram beim Öffnen: true = „Gefolgt“, false = „Für dich“ (wie Instagram selbst).
     * Gesperrt wird dabei nichts – man fängt nur auf der gewählten Seite an.
     */
    val instagramFollowingFeed: Boolean = true,
    /** Instagram: regelmäßige Pause mit Frage, die man abwarten muss. */
    val instagramPause: Boolean = true,
    /** Alle so viele Minuten Instagram-Nutzung kommt eine Pause. */
    val pauseEveryMinutes: Int = 5,
    /** So viele Sekunden dauert die Pause, bevor man sie schließen kann. */
    val pauseSeconds: Int = 10,
    /** Text der Pause. */
    val pauseText: String = DEFAULT_PAUSE_TEXT,
) {
    fun rulesFor(app: TargetApp): AppRules = when (app) {
        TargetApp.INSTAGRAM -> instagram
        TargetApp.YOUTUBE -> youtube
    }

    fun withRules(app: TargetApp, rules: AppRules): Settings = when (app) {
        TargetApp.INSTAGRAM -> copy(instagram = rules)
        TargetApp.YOUTUBE -> copy(youtube = rules)
    }

    /** Hält alle Werte in sinnvollen Grenzen (z. B. nach dem Laden einer Sicherung). */
    fun sanitized(): Settings = copy(
        instagram = instagram.sanitized(),
        youtube = youtube.sanitized(),
        waitSeconds = waitSeconds.coerceIn(WAIT_MIN, WAIT_MAX),
        grantMinutes = grantMinutes.coerceIn(GRANT_MIN, GRANT_MAX),
        sentence = sentence.trim().ifEmpty { DEFAULT_SENTENCE },
        resetHour = resetHour.coerceIn(0, 23),
        pauseEveryMinutes = pauseEveryMinutes.coerceIn(PAUSE_EVERY_MIN, PAUSE_EVERY_MAX),
        pauseSeconds = pauseSeconds.coerceIn(PAUSE_SECONDS_MIN, PAUSE_SECONDS_MAX),
        pauseText = pauseText.trim().ifEmpty { DEFAULT_PAUSE_TEXT },
    )

    companion object {
        const val DEFAULT_SENTENCE =
            "Ich entscheide mich bewusst dafür, jetzt weiterzuscrollen, obwohl ich mir ein Limit gesetzt habe."
        const val DEFAULT_PAUSE_TEXT = "Muss das sein?"
        const val PAUSE_EVERY_MIN = 1
        const val PAUSE_EVERY_MAX = 60
        const val PAUSE_SECONDS_MIN = 5
        const val PAUSE_SECONDS_MAX = 120
        const val LIMIT_MIN = 5
        const val LIMIT_MAX = 240
        const val WAIT_MIN = 30
        const val WAIT_MAX = 600
        const val GRANT_MIN = 1
        const val GRANT_MAX = 30
    }
}

private fun AppRules.sanitized() =
    copy(dailyLimitMinutes = dailyLimitMinutes.coerceIn(Settings.LIMIT_MIN, Settings.LIMIT_MAX))
