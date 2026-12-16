package io.github.fabiannxt.scrollno.logic

/** Einfaches Rechteck in Bildschirm-Pixeln (ohne Android, damit testbar). */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
    val area get() = width.toLong() * height
}

/**
 * YouTube: Die Shorts-Reihe auf der Startseite hat keine Element-Namen. Erkennbar ist sie nur an
 * ihrer Überschrift „Shorts“.
 *
 * AUSNAHME von der Regel „keine Texte lesen“ (mit der Besitzerin abgesprochen am 16.12.2026):
 * Nur in YouTube, nur der Vergleich „lautet dieser Text genau ‚Shorts‘?“. Nichts wird gespeichert,
 * geloggt oder weitergegeben.
 */
object ShortsShelf {
    fun isShortsHeading(text: CharSequence?): Boolean =
        text != null && text.toString().trim().equals("Shorts", ignoreCase = true)

    /**
     * Bereich der Reihe: das erste übergeordnete Element der Überschrift, das deutlich höher ist
     * als die Überschrift selbst (also auch die Kacheln enthält), fast die volle Breite hat und
     * nicht den ganzen Bildschirm füllt.
     *
     * @param ancestors übergeordnete Elemente, vom nächsten zum entferntesten
     */
    fun shelfArea(header: Box, ancestors: List<Box>, screen: Box): Box? =
        ancestors.firstOrNull {
            it.height >= header.height * 3 &&
                it.width * 10 >= screen.width * 8 &&
                it.top <= header.top &&
                !isFullscreen(it.area, screen.area)
        }
}
