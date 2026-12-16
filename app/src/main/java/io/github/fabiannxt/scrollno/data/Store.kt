package io.github.fabiannxt.scrollno.data

import android.content.Context
import android.content.SharedPreferences
import io.github.fabiannxt.scrollno.logic.Settings
import io.github.fabiannxt.scrollno.logic.SettingsCodec
import io.github.fabiannxt.scrollno.logic.TargetApp
import io.github.fabiannxt.scrollno.logic.dayKey
import java.time.ZoneId

/**
 * Alles, was ScrollNo speichert – nur lokal auf dem Handy (keine Cloud-Sicherung,
 * siehe allowBackup="false"). Gespeichert werden nur Einstellungen, Minuten pro Tag
 * und Zeitpunkte – keine Inhalte aus Instagram oder YouTube.
 */
class Store private constructor(private val prefs: SharedPreferences) {

    // ---------- Einstellungen ----------

    var settings: Settings
        get() = prefs.getString(K_SETTINGS, null)?.let { SettingsCodec.decode(it) } ?: Settings()
        set(value) = prefs.edit().putString(K_SETTINGS, SettingsCodec.encode(value.sanitized())).apply()

    // ---------- Nutzungszeit ----------

    private fun zone(): ZoneId = ZoneId.systemDefault()

    /** Stellt sicher, dass die Zähler zum aktuellen Tag gehören; sonst auf null. */
    private fun rollDay(now: Long, resetHour: Int) {
        val today = dayKey(now, zone(), resetHour)
        if (prefs.getString(K_DAY, null) != today) {
            prefs.edit().apply {
                putString(K_DAY, today)
                TargetApp.entries.forEach {
                    putLong(usageKey(it), 0)
                    putLong(grantKey(it), 0)
                }
            }.apply()
        }
    }

    fun usedSeconds(app: TargetApp, now: Long): Long {
        rollDay(now, settings.resetHour)
        return prefs.getLong(usageKey(app), 0)
    }

    fun addUsage(app: TargetApp, seconds: Long, now: Long) {
        if (seconds <= 0) return
        rollDay(now, settings.resetHour)
        prefs.edit().putLong(usageKey(app), prefs.getLong(usageKey(app), 0) + seconds).apply()
    }

    fun grantUntil(app: TargetApp, now: Long): Long {
        rollDay(now, settings.resetHour)
        return prefs.getLong(grantKey(app), 0)
    }

    fun grant(app: TargetApp, until: Long) = prefs.edit().putLong(grantKey(app), until).apply()

    // ---------- Einstellungen entsperren ----------

    var settingsUnlockedUntil: Long
        get() = prefs.getLong(K_UNLOCK, 0)
        set(v) = prefs.edit().putLong(K_UNLOCK, v).apply()

    /** Zeitpunkt, an dem der Dienst zum ersten Mal lief (0 = noch nie). */
    var firstServiceStart: Long
        get() = prefs.getLong(K_FIRST_START, 0)
        set(v) = prefs.edit().putLong(K_FIRST_START, v).apply()

    /**
     * Einstellungen sind frei änderbar, solange die Einrichtung läuft
     * (Dienst noch nie aktiv oder erst vor kurzem eingeschaltet) – danach nur nach der Wartezeit.
     */
    fun settingsEditable(now: Long): Boolean {
        val first = firstServiceStart
        if (first == 0L || now - first < SETUP_GRACE_MS) return true
        return settingsUnlockedUntil > now
    }

    // ---------- Diagnose ----------

    var diagnosisArmed: Boolean
        get() = prefs.getBoolean(K_DIAG_ARMED, false)
        set(v) = prefs.edit().putBoolean(K_DIAG_ARMED, v).apply()

    var diagnosisText: String?
        get() = prefs.getString(K_DIAG_TEXT, null)
        set(v) = prefs.edit().putString(K_DIAG_TEXT, v).apply()

    // ---------- Oberfläche ----------

    fun isExpanded(key: String, default: Boolean = true) = prefs.getBoolean("ui_expanded_$key", default)
    fun setExpanded(key: String, value: Boolean) = prefs.edit().putBoolean("ui_expanded_$key", value).apply()

    private fun usageKey(app: TargetApp) = "usage_${app.name}"
    private fun grantKey(app: TargetApp) = "grant_${app.name}"

    companion object {
        private const val K_SETTINGS = "settings"
        private const val K_DAY = "usage_day"
        private const val K_UNLOCK = "settings_unlocked_until"
        private const val K_FIRST_START = "first_service_start"
        private const val K_DIAG_ARMED = "diag_armed"
        private const val K_DIAG_TEXT = "diag_text"

        /** Nach dem ersten Einschalten hat man so lange Zeit, alles einzustellen. */
        const val SETUP_GRACE_MS = 15 * 60_000L

        /** Wartezeit, um die Einstellungen zu entsperren. */
        const val UNLOCK_WAIT_SECONDS = 120

        /** So lange bleiben die Einstellungen danach offen. */
        const val UNLOCK_WINDOW_MS = 10 * 60_000L

        @Volatile private var instance: Store? = null

        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext.getSharedPreferences("scrollno", Context.MODE_PRIVATE))
                .also { instance = it }
        }
    }
}
