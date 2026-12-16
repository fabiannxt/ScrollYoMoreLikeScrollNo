package io.github.fabiannxt.scrollno.logic

import java.time.Instant
import java.time.ZoneId

/**
 * Tages-Schlüssel mit verschobenem Tageswechsel: Bei resetHour = 4 gehört
 * 02:30 Uhr noch zum Vortag. So zählt spätes Scrollen nicht für den nächsten Tag.
 */
fun dayKey(epochMs: Long, zone: ZoneId, resetHour: Int): String =
    Instant.ofEpochMilli(epochMs).atZone(zone).minusHours(resetHour.toLong()).toLocalDate().toString()

/** Zeitpunkt, an dem der aktuelle „Tag“ endet (nächster Reset). */
fun nextResetAt(epochMs: Long, zone: ZoneId, resetHour: Int): Long {
    val now = Instant.ofEpochMilli(epochMs).atZone(zone)
    var reset = now.toLocalDate().atTime(resetHour, 0).atZone(zone)
    if (!reset.isAfter(now)) reset = now.toLocalDate().plusDays(1).atTime(resetHour, 0).atZone(zone)
    return reset.toInstant().toEpochMilli()
}

/**
 * Dürfen die Regeln gerade geändert werden?
 * Frei, wenn die Sperre aus ist, während der Einrichtung (Dienst noch nie gelaufen oder erst
 * vor kurzem eingeschaltet) oder solange ein Entsperren gilt.
 */
fun rulesEditable(lockRules: Boolean, firstServiceStart: Long, unlockedUntil: Long, now: Long, setupGraceMs: Long): Boolean =
    !lockRules || firstServiceStart == 0L || now - firstServiceStart < setupGraceMs || unlockedUntil > now

sealed interface Access {
    data object Allowed : Access
    data class NeedsHurdle(val mode: HurdleMode) : Access
    data object LockedForToday : Access
}

/**
 * Darf die App gerade benutzt werden?
 *
 * @param usedSeconds heute schon verbrauchte Zeit
 * @param grantUntil bis wann eine geschaffte Hürde noch gilt (0 = keine)
 */
fun accessFor(
    app: TargetApp,
    settings: Settings,
    usedSeconds: Long,
    grantUntil: Long,
    now: Long,
): Access {
    val rules = settings.rulesFor(app)
    if (!rules.limitEnabled) return Access.Allowed
    if (usedSeconds < rules.dailyLimitMinutes * 60L) return Access.Allowed
    return when (settings.hurdle) {
        HurdleMode.LOCK -> Access.LockedForToday
        else -> if (grantUntil > now) Access.Allowed else Access.NeedsHurdle(settings.hurdle)
    }
}

/** Vergleich für „Satz abtippen“: Groß-/Kleinschreibung zählt, Leerzeichen am Rand und doppelte nicht. */
fun sentenceMatches(expected: String, typed: String): Boolean =
    normalizeSpaces(expected) == normalizeSpaces(typed)

private fun normalizeSpaces(s: String) = s.trim().replace(Regex("\\s+"), " ")

/**
 * Erkennt Einfügen statt Tippen: Wächst der Text auf einen Schlag um mehr als
 * ein langes Wort (Wortvorschläge der Tastatur setzen ganze Wörter ein), wurde eingefügt.
 */
fun looksPasted(before: String, after: String, maxJump: Int = 15): Boolean =
    after.length - before.length > maxJump
