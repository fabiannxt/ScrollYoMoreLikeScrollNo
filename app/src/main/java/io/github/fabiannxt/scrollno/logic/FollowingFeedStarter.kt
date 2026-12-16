package io.github.fabiannxt.scrollno.logic

enum class StarterStep { NOTHING, TAP_TITLE, TAP_FIRST_MENU_ITEM }

/**
 * Öffnet Instagram direkt mit dem „Gefolgt“-Feed statt „Für dich“:
 * Beim Öffnen von Instagram auf der Startseite auf den Titel oben tippen → im aufklappenden
 * Menü den **obersten** Eintrag („Gefolgt“) tippen.
 *
 * Bewusst ohne Texte zu lesen: Die Menü-Einträge haben keine eigenen Namen, aber „Gefolgt“
 * steht laut Diagnose vom 16.12.2026 (Instagram 459) ganz oben.
 *
 * Läuft nur einmal pro Öffnen und gibt nach [timeoutMs] auf.
 */
class FollowingFeedStarter(private val timeoutMs: Long = 4_000) {
    private var armedAt: Long? = null
    private var titleTapped = false

    /** Instagram ist gerade nach vorne gekommen. */
    fun onAppOpened(now: Long) {
        armedAt = now
        titleTapped = false
    }

    fun onScreen(visibleIds: Set<String>, now: Long): StarterStep {
        val since = armedAt ?: return StarterStep.NOTHING
        if (now - since > timeoutMs) return stop()
        return when {
            titleTapped && Rules.IG_MENU_ITEM in visibleIds -> {
                stop()
                StarterStep.TAP_FIRST_MENU_ITEM
            }
            !titleTapped && Rules.igHomeFeed.all { it in visibleIds } -> {
                titleTapped = true
                StarterStep.TAP_TITLE
            }
            // Instagram ging woanders auf (z. B. ein Chat) → nichts tun
            !titleTapped && visibleIds.isNotEmpty() && Rules.IG_FEED_TAB in visibleIds -> stop()
            else -> StarterStep.NOTHING
        }
    }

    private fun stop(): StarterStep {
        armedAt = null
        titleTapped = false
        return StarterStep.NOTHING
    }
}
