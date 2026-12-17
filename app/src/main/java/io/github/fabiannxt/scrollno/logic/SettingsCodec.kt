package io.github.fabiannxt.scrollno.logic

import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

/**
 * Wandelt Einstellungen in Text um und zurück – für die Speicherung auf dem Handy
 * und für die Sicherungsdatei. Einfaches „schlüssel=wert“-Format, lesbar und
 * ohne Zusatzbibliothek. Unbekannte oder kaputte Werte fallen auf den Standard zurück.
 */
object SettingsCodec {
    private const val FORMAT = "scrollno-settings-1"

    fun encode(s: Settings): String {
        val p = Properties()
        p["format"] = FORMAT
        putRules(p, "instagram", s.instagram)
        putRules(p, "youtube", s.youtube)
        p["hurdle"] = s.hurdle.name
        p["waitSeconds"] = s.waitSeconds.toString()
        p["grantMinutes"] = s.grantMinutes.toString()
        p["sentence"] = s.sentence
        p["resetHour"] = s.resetHour.toString()
        p["lockRules"] = s.lockRules.toString()
        p["instagramFollowingFeed"] = s.instagramFollowingFeed.toString()
        p["instagramPause"] = s.instagramPause.toString()
        p["pauseEveryMinutes"] = s.pauseEveryMinutes.toString()
        p["pauseSeconds"] = s.pauseSeconds.toString()
        p["pauseText"] = s.pauseText
        val w = StringWriter()
        p.store(w, "ScrollNo Einstellungen")
        // Zeitstempel-Kommentarzeile entfernen, damit gleiche Einstellungen gleichen Text ergeben.
        return w.toString().lineSequence().filterNot { it.startsWith("#") && it != "#ScrollNo Einstellungen" }
            .joinToString("\n")
    }

    /** @return null, wenn der Text keine ScrollNo-Einstellungen enthält */
    fun decode(text: String): Settings? {
        val p = Properties()
        try {
            p.load(StringReader(text))
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (p.getProperty("format") != FORMAT) return null
        val d = Settings()
        return Settings(
            instagram = readRules(p, "instagram", d.instagram),
            youtube = readRules(p, "youtube", d.youtube),
            hurdle = p.getProperty("hurdle")?.let { v -> HurdleMode.entries.firstOrNull { it.name == v } } ?: d.hurdle,
            waitSeconds = p.int("waitSeconds") ?: d.waitSeconds,
            grantMinutes = p.int("grantMinutes") ?: d.grantMinutes,
            sentence = p.getProperty("sentence") ?: d.sentence,
            resetHour = p.int("resetHour") ?: d.resetHour,
            lockRules = p.bool("lockRules") ?: d.lockRules,
            instagramFollowingFeed = p.bool("instagramFollowingFeed") ?: d.instagramFollowingFeed,
            instagramPause = p.bool("instagramPause") ?: d.instagramPause,
            pauseEveryMinutes = p.int("pauseEveryMinutes") ?: d.pauseEveryMinutes,
            pauseSeconds = p.int("pauseSeconds") ?: d.pauseSeconds,
            pauseText = p.getProperty("pauseText") ?: d.pauseText,
        ).sanitized()
    }

    private fun putRules(p: Properties, prefix: String, r: AppRules) {
        p["$prefix.blockShortVideos"] = r.blockShortVideos.toString()
        p["$prefix.limitEnabled"] = r.limitEnabled.toString()
        p["$prefix.dailyLimitMinutes"] = r.dailyLimitMinutes.toString()
    }

    private fun readRules(p: Properties, prefix: String, d: AppRules) = AppRules(
        blockShortVideos = p.bool("$prefix.blockShortVideos") ?: d.blockShortVideos,
        limitEnabled = p.bool("$prefix.limitEnabled") ?: d.limitEnabled,
        dailyLimitMinutes = p.int("$prefix.dailyLimitMinutes") ?: d.dailyLimitMinutes,
    )

    private fun Properties.int(k: String) = getProperty(k)?.trim()?.toIntOrNull()
    private fun Properties.bool(k: String) = when (getProperty(k)?.trim()) {
        "true" -> true
        "false" -> false
        else -> null
    }
}
