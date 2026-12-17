package io.github.fabiannxt.scrollno.logic

/**
 * Achtsamkeits-Pause in Instagram: Nach [everySeconds] Sekunden Nutzung wird eine Pause fällig.
 * Sie bleibt fällig, bis sie vollständig abgewartet wurde – verlässt man Instagram vorher,
 * kommt sie beim Zurückkehren wieder.
 *
 * Wird einmal pro Sekunde aufgerufen. Reine Logik, ohne Android.
 */
class PauseTimer {
    private var usedSeconds = 0

    /** Eine Pause ist fällig und noch nicht abgewartet. */
    var due = false
        private set

    /** @return true, wenn die Pause gerade zu sehen sein soll */
    fun onSecond(inApp: Boolean, enabled: Boolean, everySeconds: Int): Boolean {
        if (!enabled) {
            usedSeconds = 0
            due = false
            return false
        }
        if (!inApp) return false
        if (!due) {
            usedSeconds++
            if (usedSeconds >= everySeconds) due = true
        }
        return due
    }

    /** Pause wurde ganz abgewartet und geschlossen → Zählung beginnt von vorn. */
    fun completed() {
        due = false
        usedSeconds = 0
    }
}
