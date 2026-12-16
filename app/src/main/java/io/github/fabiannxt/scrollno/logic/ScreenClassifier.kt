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

    /**
     * Instagram: Der Reels-Bereich kommt beim Wischen (auch nur teilweise) ins Bild, während die
     * untere Tab-Leiste zu sehen ist. Sofort zurück, nicht erst bestätigen.
     */
    REELS_PEEK,

    /** Instagram: ein Reel wird im Vollbild-Player angezeigt. */
    REEL_VIEWER,

    /** Instagram: ein Reel, das jemand geschickt hat (Absender wird im Player angezeigt). */
    REEL_FROM_CHAT,

    /** Instagram: ein Chat (Direktnachrichten) ist offen. */
    DM_THREAD,

    /** YouTube: der Shorts-Player ist offen. */
    SHORTS_PLAYER,

    /** YouTube: der Bereich „Du“ (Playlists, Verlauf) ist offen – Shorts von dort sind erlaubt. */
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

    /** Im Reel-Player sichtbar, wenn das Reel im Chat geschickt wurde (Diagnose 16.12.2026). */
    val igSentReelMarker = listOf("sender_username_or_fullname", "sender_profile_pic")

    /** Elemente, die es nur im Reels-Bereich gibt (nicht bei Reels im Feed). */
    val igReelsPage = listOf("clips_viewer_view_pager", "clips_viewer_container")

    /** Untere Tab-Leiste von Instagram (Hauptbildschirm). */
    val igTabBar = listOf("feed_tab", "direct_tab")

    const val IG_DIRECT_TAB = "direct_tab"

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
     * YouTube: Playlists haben kein eigenes Merkmal (Diagnose 16.12.2026, YouTube 21.49).
     * Erkennbar ist nur der ausgewählte Reiter „Du“, in dem die Playlists liegen.
     * Geprüft wird gegen die **ausgewählten** Elemente.
     */
    val ytPlaylist: List<String> = listOf("you_tab_border")

    /**
     * Elemente, über die eine Sperrfläche gelegt wird (Antippen bewirkt nichts).
     * Exakte Element-Namen.
     */
    val shieldIds: Map<TargetApp, List<String>> = mapOf(
        TargetApp.INSTAGRAM to listOf("clips_tab"),
        TargetApp.YOUTUBE to emptyList(),
    )

    /**
     * Sperrflächen nach Position, wenn der Knopf selbst keinen Namen hat:
     * Element-Name der Leiste → Platz von links (0 = ganz links).
     * YouTube: Shorts ist der zweite Knopf in der unteren Leiste `pivot_bar`.
     */
    val shieldByPosition: Map<TargetApp, List<Pair<String, Int>>> = mapOf(
        TargetApp.INSTAGRAM to emptyList(),
        TargetApp.YOUTUBE to listOf("pivot_bar" to 1),
    )

    /** Instagram-Startseite („Für dich“) – alle diese Elemente sichtbar (Diagnose 16.12.2026). */
    val igHomeFeed = listOf("main_feed_action_bar", "action_bar_title_view")

    /** Instagram: Titel oben auf der Startseite, öffnet das Menü „Gefolgt / Favoriten“. */
    const val IG_FEED_TITLE = "action_bar_title_view"

    /** Instagram: Eintrag im aufklappenden Menü (ohne eigenen Namen je Eintrag). */
    const val IG_MENU_ITEM = "context_menu_item"

    /** Instagram: Startseiten-Knopf unten (zeigt: Hauptbildschirm mit Tab-Leiste ist da). */
    const val IG_FEED_TAB = "feed_tab"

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
        val tabBar = Rules.igTabBar.any { it in s.viewIds }
        return when {
            tabBar && s.viewIds.anyMatches(Rules.igReelsPage) -> Screen.REELS_PEEK
            viewer && s.selectedIds.anyMatches(Rules.igReelsTab) -> Screen.REELS_TAB
            viewer && s.viewIds.anyMatches(Rules.igSentReelMarker) -> Screen.REEL_FROM_CHAT
            viewer -> Screen.REEL_VIEWER
            s.viewIds.anyMatches(Rules.igDmThread) -> Screen.DM_THREAD
            else -> Screen.OTHER
        }
    }

    private fun classifyYouTube(s: ScreenSnapshot): Screen = classifyYouTube(s, Rules.ytPlaylist)

    /** Mit wählbaren Playlist-Mustern (für Tests, solange die echten Namen fehlen). */
    fun classifyYouTube(s: ScreenSnapshot, playlistPatterns: List<String>): Screen = when {
        s.fullscreenIds.anyMatches(Rules.ytShortsPlayer) -> Screen.SHORTS_PLAYER
        playlistPatterns.isNotEmpty() && s.selectedIds.anyMatches(playlistPatterns) -> Screen.YT_PLAYLIST
        else -> Screen.OTHER
    }

    fun isReelPager(viewId: String?): Boolean =
        viewId != null && Rules.igReelPager.any { viewId.contains(it) }
}

/** Index des n-ten Elements von links (nach linker Kante), oder null, wenn es so viele nicht gibt. */
fun nthFromLeft(lefts: List<Int>, n: Int): Int? =
    lefts.withIndex().sortedBy { it.value }.getOrNull(n)?.index

/** Füllt ein Element mit dieser Fläche den Bildschirm (mind. 60 %)? */
fun isFullscreen(elementArea: Long, screenArea: Long): Boolean =
    screenArea > 0 && elementArea * 10 >= screenArea * 6

internal fun Set<String>.anyMatches(patterns: List<String>): Boolean =
    any { id -> patterns.any { p -> id.contains(p) } }

/** Entfernt das Paket-Präfix: „com.instagram.android:id/clips_tab“ → „clips_tab“. */
fun stripIdPrefix(fullId: String): String = fullId.substringAfter(":id/", fullId)
