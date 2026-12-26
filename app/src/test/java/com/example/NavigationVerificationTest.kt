package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.BookmarkCategory
import com.example.data.SearchEngine
import com.example.ui.state.AppDestination
import com.example.ui.state.BrowserUiState
import com.example.ui.state.LocalMediaViewModel
import com.example.ui.state.ParkPlayViewModel
import com.example.util.UrlUtils
import com.example.util.VideoAspectMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationVerificationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun dismissSafetyDialogIfShown() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("safety_confirm_button")
                .fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("home_search_input")
                    .fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("safety_confirm_button")
                .fetchSemanticsNodes().isNotEmpty()
        ) {
            composeRule.onNodeWithTag("safety_confirm_button").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
    }

    private fun waitForSeededApps() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Netflix").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun safetyDialog_dismissesToHome_andShowsThreeTabsOnly() {
        dismissSafetyDialogIfShown()

        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_videos").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("nav_browser").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("nav_library").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("hero_launch_youtube_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_bookmark_button").assertIsDisplayed()
    }

    @Test
    fun home_seedsSixCuratedStreamingApps_andNoLegacyDefaults() {
        dismissSafetyDialogIfShown()
        waitForSeededApps()

        listOf("YouTube", "Netflix", "JioHotstar", "Apple TV+", "YouTube Music", "Prime Video").forEach { appName ->
            assertTrue(
                "Expected app tile visible: $appName",
                composeRule.onAllNodesWithText(appName).fetchSemanticsNodes().isNotEmpty()
            )
        }
        listOf("Dailymotion", "Vimeo", "Twitch", "TED Talks", "Archive.org").forEach { legacy ->
            assertTrue(
                "Legacy bookmark should be removed: $legacy",
                composeRule.onAllNodesWithText(legacy).fetchSemanticsNodes().isEmpty()
            )
        }
        assertTrue(composeRule.onAllNodesWithTag("hero_resume_last_button").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun bottomNav_visitsVideosAndSettings_andBackReturnsHome() {
        dismissSafetyDialogIfShown()

        // Home -> Videos -> Back -> Home
        composeRule.onNodeWithTag("nav_videos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("videos_browse_button").assertIsDisplayed()
        composeRule.onNodeWithTag("videos_allow_scan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("videos_pick_single_button").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()

        // Home -> Settings -> toggle setup guide -> Back -> Home
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_guide_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
    }

    @Test
    fun homeSearch_andBookmarkDialog_navigateCleanly() {
        dismissSafetyDialogIfShown()

        // Open and cancel Add Bookmark dialog from Home
        composeRule.onNodeWithTag("home_add_bookmark_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()

        // Enter URL on Home search bar -> navigates into Browser with slim top bar
        composeRule.onNodeWithTag("home_search_input").performTextInput("https://example.com")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_go_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_slim_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_bar_home_button").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_bar_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_bar_url_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_bar_fullscreen_button").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_floating_menu_dot").assertIsDisplayed()
    }

    @Test
    fun tappingNetflix_opensDirectBrowserWithDrmNotice_andBackStackWorks() {
        dismissSafetyDialogIfShown()
        waitForSeededApps()

        composeRule.onNodeWithText("Netflix").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_slim_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_drm_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_site_switch_overlay").assertIsDisplayed()

        // Open menu -> Back #1 closes menu, stays in Browser
        composeRule.onNodeWithTag("browser_floating_menu_dot").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_floating_menu_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_keyboard_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_car_player_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_shield_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_desktop_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_rotate_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_bookmark_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_home_button").assertIsDisplayed()

        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_slim_top_bar").assertIsDisplayed()

        // Open keyboard via menu -> Back #1 closes keyboard, stays in Browser
        composeRule.onNodeWithTag("browser_floating_menu_dot").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_keyboard_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("car_touch_keyboard").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_slim_top_bar").assertIsDisplayed()

        // Tap slim top bar Home button -> returns to Home and shows single Resume card
        composeRule.onNodeWithTag("browser_bar_home_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_resume_last_button").assertIsDisplayed()
    }

    @Test
    fun browserBack_withEmptyHistory_returnsToHome() {
        dismissSafetyDialogIfShown()
        waitForSeededApps()

        composeRule.onNodeWithTag("hero_launch_youtube_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_slim_top_bar").assertIsDisplayed()

        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_resume_last_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w900dp-h480dp-land")
    fun wideCarDisplay_switchesAllThreeTabsViaNavRail() {
        dismissSafetyDialogIfShown()

        composeRule.onNodeWithTag("nav_videos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("videos_browse_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_guide_toggle").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
    }

    @Test
    fun defaults_mobileView_exploreSignedOut_siteSwitchOverlay_andFavicons() = runTest {
        assertEquals(SearchEngine.GOOGLE, AppSettings().searchEngine)
        assertEquals("", BrowserUiState().currentUrl)
        assertTrue(UrlUtils.resolveInput("cats", SearchEngine.GOOGLE).startsWith("https://www.google.com/search?q="))

        // Mobile view by default unless user explicitly enables Desktop mode
        assertFalse(UrlUtils.smartDesktopModeForUrl("https://m.youtube.com", defaultDesktop = false))
        assertFalse(UrlUtils.smartDesktopModeForUrl("https://music.youtube.com", defaultDesktop = false))
        assertFalse(UrlUtils.smartDesktopModeForUrl("https://www.netflix.com", defaultDesktop = false))
        assertFalse(UrlUtils.smartDesktopModeForUrl("https://www.hotstar.com/in", defaultDesktop = false))
        assertFalse(UrlUtils.smartDesktopModeForUrl("https://tv.apple.com", defaultDesktop = false))
        assertFalse(UrlUtils.smartDesktopModeForUrl("https://www.primevideo.com", defaultDesktop = false))

        assertTrue(UrlUtils.isYouTubeBareHome("https://m.youtube.com"))
        assertFalse(UrlUtils.isYouTubeBareHome("https://m.youtube.com/results?search_query=music"))
        assertTrue(UrlUtils.isSearchResultsUrl("https://m.youtube.com/results?search_query=altroz"))
        assertTrue(UrlUtils.isSearchResultsUrl("https://www.google.com/search?q=cats"))
        assertFalse(UrlUtils.isSearchResultsUrl("https://www.netflix.com"))
        assertTrue(UrlUtils.faviconUrl("https://www.netflix.com").contains("netflix.com"))

        assertTrue(UrlUtils.isDrmStreamingSite("https://www.netflix.com"))
        assertTrue(UrlUtils.isDrmStreamingSite("https://www.hotstar.com/in"))
        assertTrue(UrlUtils.isDrmStreamingSite("https://tv.apple.com"))
        assertTrue(UrlUtils.isDrmStreamingSite("https://www.primevideo.com"))
        assertFalse(UrlUtils.isDrmStreamingSite("https://m.youtube.com"))

        val app = ApplicationProvider.getApplicationContext<ParkPlayApp>()
        val signedOutVm = ParkPlayViewModel(app.container.repository, app.container.settingsRepository) { false }
        val signedInVm = ParkPlayViewModel(app.container.repository, app.container.settingsRepository) { true }
        val mediaVm = LocalMediaViewModel(app.container.repository)

        AppDestination.entries.forEach { dest ->
            signedOutVm.navigateTo(dest)
            assertEquals(dest, signedOutVm.currentDestination.value)
        }

        // Signed-out bare YouTube opens Explore feed with site-switch curtain active
        signedOutVm.openUrlInBrowser("https://m.youtube.com")
        assertEquals(UrlUtils.YOUTUBE_EXPLORE_URL, signedOutVm.browserState.value.currentUrl)
        assertFalse(signedOutVm.browserState.value.isDesktopMode)
        assertTrue(signedOutVm.browserState.value.isSwitchingSite)
        signedOutVm.onPageCommitVisible(UrlUtils.YOUTUBE_EXPLORE_URL)
        assertFalse(signedOutVm.browserState.value.isSwitchingSite)

        // Switching to Netflix triggers opaque site-switch curtain until Netflix commits
        signedOutVm.openUrlInBrowser("https://www.netflix.com")
        assertEquals("https://www.netflix.com", signedOutVm.browserState.value.currentUrl)
        assertFalse(signedOutVm.browserState.value.isDesktopMode)
        assertTrue(signedOutVm.browserState.value.isSwitchingSite)
        // Old YouTube commit must NOT drop the curtain while Netflix is loading
        signedOutVm.onPageCommitVisible("https://m.youtube.com/feed/explore")
        assertTrue(signedOutVm.browserState.value.isSwitchingSite)
        signedOutVm.onPageCommitVisible("https://www.netflix.com/browse")
        assertFalse(signedOutVm.browserState.value.isSwitchingSite)

        // Signed-in YouTube opens personalized home feed
        signedInVm.openUrlInBrowser("https://m.youtube.com")
        assertEquals(UrlUtils.YOUTUBE_MOBILE_URL, signedInVm.browserState.value.currentUrl)

        signedOutVm.setVideoAspectMode(VideoAspectMode.ZOOM)
        assertEquals(VideoAspectMode.ZOOM, signedOutVm.browserState.value.videoAspectMode)

        signedOutVm.onCinemaModeResult(true)
        assertTrue(signedOutVm.browserState.value.isCinemaExpanded)
        signedOutVm.onCinemaModeResult(false)
        assertFalse(signedOutVm.browserState.value.isCinemaExpanded)

        signedOutVm.onNativeFullscreenChanged(true)
        assertTrue(signedOutVm.browserState.value.isNativeFullscreen)
        signedOutVm.onNativeFullscreenChanged(false)
        assertFalse(signedOutVm.browserState.value.isNativeFullscreen)

        signedOutVm.saveBookmark(0, "Test Clip", "https://example.com/clip", BookmarkCategory.VIDEO)
        assertNull(mediaVm.uiState.value.activeVideo)
        mediaVm.closeActiveVideo()
        assertNull(mediaVm.uiState.value.activeVideo)
    }
}
