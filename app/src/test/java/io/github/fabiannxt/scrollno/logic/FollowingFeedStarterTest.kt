package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
import org.junit.Test

/** Element-Namen aus der Diagnose vom 16.12.2026 (Instagram 459), keine persönlichen Daten. */
class FollowingFeedStarterTest {
    private val home = setOf("main_feed_action_bar", "action_bar_title_view", "feed_tab", "clips_tab", "row_feed_button_like")
    private val menu = setOf("context_menu", "context_menu_item", "context_menu_item_label")
    private val followingFeed = setOf("action_bar_button_back", "action_bar_title", "row_feed_button_like")
    private val profile = setOf("feed_tab", "profile_tab", "profile_header_container")

    @Test
    fun opensFollowingFeedOnStart() {
        val s = FollowingFeedStarter()
        s.onAppOpened(0)
        assertEquals(StarterStep.TAP_TITLE, s.onScreen(home, 100))
        assertEquals(StarterStep.NOTHING, s.onScreen(home, 300)) // Menü kommt noch
        assertEquals(StarterStep.TAP_FIRST_MENU_ITEM, s.onScreen(menu, 500))
        assertEquals(StarterStep.NOTHING, s.onScreen(followingFeed, 900))
        // danach nicht nochmal, auch wenn man zur Startseite zurückgeht
        assertEquals(StarterStep.NOTHING, s.onScreen(home, 5_000))
    }

    @Test
    fun doesNothingWithoutAppStart() {
        val s = FollowingFeedStarter()
        assertEquals(StarterStep.NOTHING, s.onScreen(home, 0))
    }

    @Test
    fun givesUpWhenInstagramOpensElsewhere() {
        val s = FollowingFeedStarter()
        s.onAppOpened(0)
        assertEquals(StarterStep.NOTHING, s.onScreen(profile, 100))
        assertEquals(StarterStep.NOTHING, s.onScreen(home, 500))
    }

    @Test
    fun givesUpAfterTimeout() {
        val s = FollowingFeedStarter(timeoutMs = 4_000)
        s.onAppOpened(0)
        assertEquals(StarterStep.NOTHING, s.onScreen(home, 5_000))
    }
}
