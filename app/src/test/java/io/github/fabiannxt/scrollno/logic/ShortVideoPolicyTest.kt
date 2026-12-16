package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortVideoPolicyTest {
    private val ig = TargetApp.INSTAGRAM

    @Test
    fun reelsTabIsAlwaysBlockedWithHomeTab() {
        val p = ShortVideoPolicy()
        val v = p.onScreen(ig, Screen.REELS_TAB, 0)
        assertEquals(Decision.BLOCK, v.decision)
        assertEquals(BlockAction.GO_HOME_TAB, v.action)
    }

    @Test
    fun reelFromFeedOrExploreIsBlocked() {
        val p = ShortVideoPolicy()
        p.onScreen(ig, Screen.OTHER, 0)
        assertEquals(Decision.BLOCK, p.onScreen(ig, Screen.REEL_VIEWER, 100).decision)
    }

    @Test
    fun reelOpenedFromChatIsAllowed() {
        val p = ShortVideoPolicy()
        p.onScreen(ig, Screen.DM_THREAD, 1_000)
        assertEquals(Decision.ALLOW, p.onScreen(ig, Screen.REEL_VIEWER, 2_000).decision)
        // weitere Inhalts-Ereignisse im selben Player bleiben erlaubt
        assertEquals(Decision.ALLOW, p.onScreen(ig, Screen.REEL_VIEWER, 9_000).decision)
    }

    @Test
    fun chatSeenLongAgoDoesNotCount() {
        val p = ShortVideoPolicy(dmWindowMs = 4_000)
        p.onScreen(ig, Screen.DM_THREAD, 0)
        assertEquals(Decision.BLOCK, p.onScreen(ig, Screen.REEL_VIEWER, 10_000).decision)
    }

    @Test
    fun swipingToNextReelAfterChatReelIsBlocked() {
        val p = ShortVideoPolicy(openGraceMs = 1_500)
        p.onScreen(ig, Screen.DM_THREAD, 0)
        p.onScreen(ig, Screen.REEL_VIEWER, 500)
        // Aufbau des Players direkt nach dem Öffnen: kein Wischen
        assertEquals(Decision.ALLOW, p.onReelPagerScrolled(1_000).decision)
        // später gewischt: fremdes Reel
        assertEquals(Decision.BLOCK, p.onReelPagerScrolled(5_000).decision)
        // und der Player bleibt danach geblockt
        assertEquals(Decision.BLOCK, p.onScreen(ig, Screen.REEL_VIEWER, 5_100).decision)
    }

    @Test
    fun backToChatThenAnotherSentReelIsAllowedAgain() {
        val p = ShortVideoPolicy()
        p.onScreen(ig, Screen.DM_THREAD, 0)
        p.onScreen(ig, Screen.REEL_VIEWER, 500)
        p.onReelPagerScrolled(5_000)
        p.onScreen(ig, Screen.DM_THREAD, 6_000)
        assertEquals(Decision.ALLOW, p.onScreen(ig, Screen.REEL_VIEWER, 7_000).decision)
    }

    /** Fehler vom 16.12.2026: Startseite, Nachrichten, Profil wurden geblockt. */
    @Test
    fun smallOrHiddenReelElementsDoNotCount() {
        fun c(app: TargetApp, ids: Set<String>, sel: Set<String> = emptySet(), full: Set<String> = emptySet()) =
            ScreenClassifier.classify(app, ScreenSnapshot(ids, sel, full))
        // Reel im Feed (klein, nicht bildschirmfüllend) → Startseite bleibt normal
        assertEquals(Screen.OTHER, c(ig, setOf("feed_tab", "clips_video_container", "clips_media_component")))
        // Reels-Tab-Knopf ist ausgewählt gemeldet, aber kein Player sichtbar → kein Block
        assertEquals(Screen.OTHER, c(ig, setOf("feed_tab", "clips_tab", "profile_tab"), sel = setOf("clips_tab")))
        // Shorts-Reihe auf der YouTube-Startseite → kein Block
        assertEquals(Screen.OTHER, c(TargetApp.YOUTUBE, setOf("reel_recycler", "reel_item")))
        assertTrue(isFullscreen(1080L * 2000, 1080L * 2340))
        assertFalse(isFullscreen(1080L * 600, 1080L * 2340))
    }

    @Test
    fun youtubeShortsFromPlaylistAreAllowedIncludingSwiping() {
        val p = ShortVideoPolicy()
        val yt = TargetApp.YOUTUBE
        p.onScreen(yt, Screen.YT_PLAYLIST, 1_000)
        assertEquals(Decision.ALLOW, p.onScreen(yt, Screen.SHORTS_PLAYER, 2_000).decision)
        // weiter in der Playlist wischen: bleibt erlaubt
        assertEquals(Decision.ALLOW, p.onScreen(yt, Screen.SHORTS_PLAYER, 30_000).decision)
        // raus und über die Startseite rein → geblockt
        p.onScreen(yt, Screen.OTHER, 31_000)
        assertEquals(Decision.BLOCK, p.onScreen(yt, Screen.SHORTS_PLAYER, 32_000).decision)
    }

    /** Element-Namen aus der Diagnose vom 16.12.2026 (YouTube 21.49). */
    @Test
    fun youtubeYouTabCountsAsPlaylistArea() {
        val home = ScreenSnapshot(setOf("pivot_bar", "results", "home_tabs_bar"), setOf("image", "text"))
        val you = ScreenSnapshot(setOf("pivot_bar", "results", "you_tab_border"), setOf("you_tab_border", "pivot_bar_thumbnail"))
        val shorts = ScreenSnapshot(
            setOf("pivot_bar", "reel_recycler", "reel_watch_player"),
            fullscreenIds = setOf("reel_recycler", "reel_watch_player", "reel_player_page_container"),
        )
        assertEquals(Screen.OTHER, ScreenClassifier.classify(TargetApp.YOUTUBE, home))
        assertEquals(Screen.YT_PLAYLIST, ScreenClassifier.classify(TargetApp.YOUTUBE, you))
        assertEquals(Screen.SHORTS_PLAYER, ScreenClassifier.classify(TargetApp.YOUTUBE, shorts))
        // nur sichtbar, aber nicht ausgewählt → zählt nicht
        assertEquals(Screen.OTHER, ScreenClassifier.classifyYouTube(ScreenSnapshot(setOf("you_tab_border")), listOf("you_tab_border")))
    }

    @Test
    fun shortsButtonIsSecondFromLeft() {
        // Knöpfe in beliebiger Reihenfolge gemeldet: Home(0), Shorts(200), +(400), Du(800)
        assertEquals(3, nthFromLeft(listOf(400, 800, 0, 200), 1))
        assertEquals(null, nthFromLeft(listOf(0), 1))
    }

    /** Element-Namen aus der Chat-Diagnose vom 16.12.2026 (Instagram 459). */
    @Test
    fun sentReelIsRecognizedBySenderInfo() {
        val viewer = setOf("clips_viewer_view_pager", "clips_viewer_container", "clips_video_container")
        val sent = ScreenSnapshot(viewer + setOf("sender_username_or_fullname", "sender_profile_pic"), fullscreenIds = viewer)
        val other = ScreenSnapshot(viewer + setOf("like_button"), fullscreenIds = viewer)
        assertEquals(Screen.REEL_FROM_CHAT, ScreenClassifier.classify(ig, sent))
        assertEquals(Screen.REEL_VIEWER, ScreenClassifier.classify(ig, other))
        val dm = ScreenSnapshot(setOf("direct_thread_header", "row_thread_composer_edittext"))
        assertEquals(Screen.DM_THREAD, ScreenClassifier.classify(ig, dm))

        // auch ohne vorher gesehenen Chat erlaubt (z. B. aus einer Benachrichtigung geöffnet)
        val p = ShortVideoPolicy()
        assertEquals(Decision.ALLOW, p.onScreen(ig, Screen.REEL_FROM_CHAT, 10_000).decision)
        // Wischen zum nächsten (fremden) Reel bleibt geblockt
        assertEquals(Decision.BLOCK, p.onReelPagerScrolled(15_000).decision)
        assertEquals(Decision.BLOCK, p.onScreen(ig, Screen.REEL_VIEWER, 15_100).decision)
    }

    /** Fehler vom 16.12.2026: Beim Wischen von Startseite/Nachrichten kamen kurz die Reels. */
    @Test
    fun reelsPeekingInWhileSwipingGoesBackImmediately() {
        val peek = ScreenSnapshot(setOf("feed_tab", "direct_tab", "clips_viewer_view_pager", "list"))
        assertEquals(Screen.REELS_PEEK, ScreenClassifier.classify(ig, peek))
        // Reel aus dem Chat (keine Tab-Leiste) ist kein „Peek“
        val viewer = setOf("clips_viewer_view_pager", "clips_viewer_container")
        assertEquals(Screen.REEL_FROM_CHAT, ScreenClassifier.classify(ig, ScreenSnapshot(viewer + "sender_profile_pic", fullscreenIds = viewer)))

        val p = ShortVideoPolicy()
        // Wunsch 16.12.2026: Reels überspringen.
        // von den Nachrichten Richtung Reels gewischt → weiter zur Startseite
        p.onScreen(ig, Screen.OTHER, 0, selectedIds = setOf("direct_tab", "tab_icon"))
        val v = p.onScreen(ig, Screen.REELS_PEEK, 100)
        assertEquals(Decision.BLOCK, v.decision)
        assertEquals(BlockAction.GO_HOME_TAB, v.action)
        assertTrue(v.urgent)
        // von der Startseite Richtung Reels → weiter zu den Nachrichten
        p.onScreen(ig, Screen.OTHER, 1_000, selectedIds = setOf("feed_tab"))
        assertEquals(BlockAction.GO_DIRECT_TAB, p.onScreen(ig, Screen.REELS_PEEK, 1_100).action)

        val g = BlockGate()
        assertEquals(GateResult.ACT, g.onUrgent(0))
        // während Instagram noch umschaltet: nicht nochmal eingreifen
        assertEquals(GateResult.NOTHING, g.onUrgent(300))
        assertEquals(GateResult.NOTHING, g.onUrgent(1_200))
        assertEquals(GateResult.ACT, g.onUrgent(1_600))
    }

    @Test
    fun youtubeShortsAlwaysBlocked() {
        val p = ShortVideoPolicy()
        assertEquals(Decision.BLOCK, p.onScreen(TargetApp.YOUTUBE, Screen.SHORTS_PLAYER, 0).decision)
        assertEquals(Decision.ALLOW, p.onScreen(TargetApp.YOUTUBE, Screen.OTHER, 0).decision)
    }

    @Test
    fun classifierRecognizesScreensFromViewIds() {
        fun c(app: TargetApp, ids: Set<String>, sel: Set<String> = emptySet(), full: Set<String> = emptySet()) =
            ScreenClassifier.classify(app, ScreenSnapshot(ids + full, sel, full))
        val pager = setOf("clips_viewer_view_pager")
        assertEquals(Screen.REELS_TAB, c(ig, setOf("clips_tab"), setOf("clips_tab"), full = pager))
        assertEquals(Screen.REEL_VIEWER, c(ig, setOf("like_button"), full = pager))
        // Reels-Bereich mit Tab-Leiste = Reels-Tab offen → sofort zurück
        assertEquals(Screen.REELS_PEEK, c(ig, setOf("clips_tab", "feed_tab"), full = pager))
        assertEquals(Screen.DM_THREAD, c(ig, setOf("row_thread_composer_edittext", "thread_title")))
        assertEquals(Screen.OTHER, c(ig, setOf("feed_tab", "row_feed_photo_imageview")))
        assertEquals(Screen.SHORTS_PLAYER, c(TargetApp.YOUTUBE, emptySet(), full = setOf("reel_player_page_container")))
        assertEquals(Screen.OTHER, c(TargetApp.YOUTUBE, setOf("watch_player", "results")))
        assertEquals("clips_tab", stripIdPrefix("com.instagram.android:id/clips_tab"))
    }

    @Test
    fun blockNeedsConfirmationAndHasCooldown() {
        val g = BlockGate(confirmMinMs = 150, confirmMaxMs = 1_200, cooldownMs = 2_000)
        assertEquals(GateResult.CHECK_AGAIN, g.onVerdict(true, 0))
        assertEquals(GateResult.ACT, g.onVerdict(true, 250))
        // direkt danach nicht noch einmal (kein doppeltes Zurück)
        assertEquals(GateResult.NOTHING, g.onVerdict(true, 600))
        assertEquals(GateResult.NOTHING, g.onVerdict(true, 1_900))
        // nach der Pause wieder mit Bestätigung
        assertEquals(GateResult.CHECK_AGAIN, g.onVerdict(true, 2_400))
        assertEquals(GateResult.ACT, g.onVerdict(true, 2_700))
    }

    @Test
    fun shortGlitchDoesNotBlock() {
        val g = BlockGate()
        assertEquals(GateResult.CHECK_AGAIN, g.onVerdict(true, 0))
        assertEquals(GateResult.NOTHING, g.onVerdict(false, 250)) // war nur ein Zwischenzustand
        assertEquals(GateResult.CHECK_AGAIN, g.onVerdict(true, 500))
    }
}
