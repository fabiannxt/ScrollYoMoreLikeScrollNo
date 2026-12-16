package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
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

    @Test
    fun youtubeShortsAlwaysBlocked() {
        val p = ShortVideoPolicy()
        assertEquals(Decision.BLOCK, p.onScreen(TargetApp.YOUTUBE, Screen.SHORTS_PLAYER, 0).decision)
        assertEquals(Decision.ALLOW, p.onScreen(TargetApp.YOUTUBE, Screen.OTHER, 0).decision)
    }

    @Test
    fun classifierRecognizesScreensFromViewIds() {
        fun c(app: TargetApp, ids: Set<String>, sel: Set<String> = emptySet()) =
            ScreenClassifier.classify(app, ScreenSnapshot(ids, sel))
        assertEquals(Screen.REELS_TAB, c(ig, setOf("clips_viewer_view_pager", "clips_tab"), setOf("clips_tab")))
        assertEquals(Screen.REEL_VIEWER, c(ig, setOf("clips_viewer_view_pager", "clips_tab", "feed_tab")))
        assertEquals(Screen.DM_THREAD, c(ig, setOf("row_thread_composer_edittext", "thread_title")))
        assertEquals(Screen.OTHER, c(ig, setOf("feed_tab", "row_feed_photo_imageview")))
        assertEquals(Screen.SHORTS_PLAYER, c(TargetApp.YOUTUBE, setOf("reel_player_page_container")))
        assertEquals(Screen.OTHER, c(TargetApp.YOUTUBE, setOf("watch_player", "results")))
        assertEquals("clips_tab", stripIdPrefix("com.instagram.android:id/clips_tab"))
    }
}
