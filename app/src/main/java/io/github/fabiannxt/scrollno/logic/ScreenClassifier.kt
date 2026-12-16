package io.github.fabiannxt.scrollno.logic

/**
 * Was ScrollNo vom Bildschirm einer beobachteten App sieht – bewusst nur die
 * technischen Namen der Bildschirm-Elemente (z. B. „clips_viewer_view_pager“),
 * niemals Texte, Namen oder Nachrichten.
 *
 * Es zählen nur **sichtbare** Elemente: Instagram behält z. B. den Reels-Bildschirm unsichtbar im
 * Hintergrund, nachdem man ihn einmal geöffnet hat – der darf nicht als „Reels offen“ gelten.
 *
 * @param viewIds  sichtbare Element-Namen ohne Paket-Präfix
 * @param selectedIds sichtbare Elemente, die gerade „ausgewählt“ sind (z. B. der aktive Tab)
 * @param fullscreenIds sichtbare Elemente, die (fast) den ganzen Bildschirm füllen
 */
data class ScreenSnapshot(
    val viewIds: Set<String>,
    val selectedIds: Set<String> = emptySet(),
    val fullscreenIds: Set<String> = emptySet(),
)

enum class Screen {
    /** Instagram: der Reels-Tab unten ist aktiv. */
    REELS_TAB,

    /** Instagram: ein Reel wird im Vollbild-Player angezeigt. */
    REEL_VIEWER,

    /** Instagram: ein Chat (Direktnachrichten) ist offen. */
    DM_THREAD,

    /** YouTube: der Shorts-Player ist offen. */
    SHORTS_PLAYER,

    /** YouTube: eine Playlist ist offen (Shorts von dort sind erlaubt). */
    YT_PLAYLIST,

    OTHER,
}

/**
 * Erkennungsregeln. Instagram und YouTube benennen ihre Elemente gelegentlich um –
 * dann werden hier die Muster ergänzt (Diagnose in der App zeigt die aktuellen Namen).
 * Es wird nach Teilstücken gesucht, damit kleine Umbenennungen nicht gleich alles brechen.
 */
object Rules {
    val igReelsTab = listOf("clips_tab")
    val igReelViewer = listOf("clips_viewer", "clips_video_container", "clips_media_component")
    val igDmThread = listOf("direct_thread", "row_thread_composer", "thread_composer", "direct_composer")

    /** Scroll-Ereignisse aus diesem Element bedeuten: zum nächsten Reel gewischt. */
    val igReelPager = listOf("clips_viewer_view_pager", "clips_viewer_pager")

    val ytShortsPlayer = listOf(
        "reel_recycler",
        "reel_player_page_container",
        "reel_watch_player",
        "reel_player_overlay",
        "shorts_player",
    )

    /**
     * YouTube: Elemente einer geöffneten Playlist. Noch leer – wird mit den Namen aus der
     * Diagnose der Besitzerin befüllt (Stand 16.12.2026).
     */
    val ytPlaylist: List<String> = emptyList()

    /**
     * Elemente, über die eine Sperrfläche gelegt wird (Antippen bewirkt nichts).
     * Exakte Element-Namen. YouTube: noch leer, bis die Diagnose die Namen von
     * Shorts-Knopf und Shorts-Reihe zeigt.
     */
    val shieldIds: Map<TargetApp, List<String>> = mapOf(
        TargetApp.INSTAGRAM to listOf("clips_tab"),
        TargetApp.YOUTUBE to emptyList(),
    )

    /** Instagram: Element, auf das man tippt, um zur Startseite zu kommen. */
    const val IG_HOME_TAB = "feed_tab"

}

object ScreenClassifier {

    fun classify(app: TargetApp, snapshot: ScreenSnapshot): Screen = when (app) {
        TargetApp.INSTAGRAM -> classifyInstagram(snapshot)
        TargetApp.YOUTUBE -> classifyYouTube(snapshot)
    }

    /**
     * Ein Reel-Player zählt nur, wenn er den Bildschirm füllt. Kleine Reels im Feed oder
     * Vorschaubilder lösen nichts aus.
     */
    private fun classifyInstagram(s: ScreenSnapshot): Screen {
        val viewer = s.fullscreenIds.anyMatches(Rules.igReelViewer)
        return when {
            viewer && s.selectedIds.anyMatches(Rules.igReelsTab) -> Screen.REELS_TAB
            viewer -> Screen.REEL_VIEWER
            s.viewIds.anyMatches(Rules.igDmThread) -> Screen.DM_THREAD
            else -> Screen.OTHER
        }
    }

    private fun classifyYouTube(s: ScreenSnapshot): Screen = classifyYouTube(s, Rules.ytPlaylist)

    /** Mit wählbaren Playlist-Mustern (für Tests, solange die echten Namen fehlen). */
    fun classifyYouTube(s: ScreenSnapshot, playlistPatterns: List<String>): Screen = when {
        s.fullscreenIds.anyMatches(Rules.ytShortsPlayer) -> Screen.SHORTS_PLAYER
        playlistPatterns.isNotEmpty() && s.viewIds.anyMatches(playlistPatterns) -> Screen.YT_PLAYLIST
        else -> Screen.OTHER
    }

    fun isReelPager(viewId: String?): Boolean =
        viewId != null && Rules.igReelPager.any { viewId.contains(it) }
}

/** Füllt ein Element mit dieser Fläche den Bildschirm (mind. 60 %)? */
fun isFullscreen(elementArea: Long, screenArea: Long): Boolean =
    screenArea > 0 && elementArea * 10 >= screenArea * 6

internal fun Set<String>.anyMatches(patterns: List<String>): Boolean =
    any { id -> patterns.any { p -> id.contains(p) } }

/** Entfernt das Paket-Präfix: „com.instagram.android:id/clips_tab“ → „clips_tab“. */
fun stripIdPrefix(fullId: String): String = fullId.substringAfter(":id/", fullId)
