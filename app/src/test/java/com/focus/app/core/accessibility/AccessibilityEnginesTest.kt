package com.focus.app.core.accessibility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityEnginesTest {

    private val spatialEngine = SpatialBucketingEngine()
    private val shortsEngine = ShortsDetectionEngine()
    private val websiteEngine = WebsiteBlockerEngine()
    private val pmEngine = ProductiveModeEngine()
    private val antiBypassEngine = AntiBypassEngine()

    @Test
    fun `spatial bucketing merges within 10px and shorts detects right-edge column`() {
        val nodes = listOf(
            SimpleNode(text = "Like", left = 920, top = 800, right = 1040, bottom = 880),
            SimpleNode(text = "Comment", left = 920, top = 920, right = 1044, bottom = 1000),
            SimpleNode(text = "Share", left = 920, top = 1040, right = 1040, bottom = 1120),
            SimpleNode(text = "12.4K", left = 920, top = 880, right = 1040, bottom = 910),
        )
        val map = spatialEngine.buildSpatialMap(nodes, screenWidthPx = 1080)
        val res = shortsEngine.detectShortForm("com.instagram.android", map)
        assertTrue(res.detected)
        assertEquals(ShortsDetectionEngine.FEATURE_INSTAGRAM_REELS, res.featureId)
        assertEquals(listOf(12_400.0), res.numbers)
    }

    @Test
    fun `instagram comment drawer aborts shorts detection and scroll diff tolerates +-2`() {
        val nodes = listOf(
            SimpleNode(viewId = "com.instagram.android:id/layout_comment_thread_edittext", text = "Add a comment", left = 100, right = 900),
            SimpleNode(text = "Like", left = 920, top = 800, right = 1040, bottom = 880),
            SimpleNode(text = "Comment", left = 920, top = 920, right = 1040, bottom = 1000),
            SimpleNode(text = "Share", left = 920, top = 1040, right = 1040, bottom = 1120),
        )
        val map = spatialEngine.buildSpatialMap(nodes, screenWidthPx = 1080)
        assertFalse(shortsEngine.detectShortForm("com.instagram.android", map).detected)

        assertFalse(shortsEngine.hasScrolled(listOf(100.0, 20.0), listOf(102.0, 20.0)))
        assertTrue(shortsEngine.hasScrolled(listOf(100.0, 20.0), listOf(350.0, 45.0)))
    }

    @Test
    fun `website blocker extracts and normalizes domain across chrome and firefox and guards editing`() {
        val chromeNodes = listOf(
            SimpleNode(viewId = "com.android.chrome:id/url_bar", text = "https://www.m.reddit.com/r/android"),
        )
        assertEquals("reddit.com", websiteEngine.extractDomainFromNodes("com.android.chrome", chromeNodes))

        val editingChromeNodes = listOf(
            SimpleNode(viewId = "com.android.chrome:id/url_action_container", isVisible = true),
            SimpleNode(viewId = "com.android.chrome:id/url_bar", text = "reddit.com"),
        )
        assertNull(websiteEngine.extractDomainFromNodes("com.android.chrome", editingChromeNodes))

        val firefoxNodes = listOf(
            SimpleNode(viewId = "ADDRESSBAR_URL_BOX", text = "m.youtube.com/watch?v=123"),
        )
        assertEquals("youtube.com", websiteEngine.extractDomainFromNodes("org.mozilla.firefox", firefoxNodes))
    }

    @Test
    fun `productive mode detects yt homepage miniplayer and extracts channel and handles`() {
        val homeNodes = listOf(
            SimpleNode(viewId = "com.google.android.youtube:id/youtube_logo", isVisible = true),
            SimpleNode(viewId = "com.google.android.youtube:id/pivot_bar", isVisible = true, isSelected = true),
            SimpleNode(viewId = "com.google.android.youtube:id/tabs_bar_text_tab_view", isSelected = true),
        )
        val homeMap = spatialEngine.buildSpatialMap(homeNodes, 1080, pivotFirstButtonSelected = true)
        assertTrue(pmEngine.isYouTubeHomePage(homeMap, homeNodes))

        val videoNodes = listOf(
            SimpleNode(viewId = "com.google.android.youtube:id/watch_panel_scrim"),
            SimpleNode(text = "Physics Wallah - Alakh Pandey", contentDescription = "Subscribe to Physics Wallah - Alakh Pandey"),
            SimpleNode(text = "Watch @PhysicsWallah for JEE"),
        )
        val extracted = pmEngine.extractYouTubeChannel(videoNodes, isVideoPage = true)
        assertEquals("Physics Wallah - Alakh Pandey", extracted.channelName)
        assertEquals(listOf("@PhysicsWallah"), extracted.handles)
    }

    @Test
    fun `anti bypass detects app info device admin split screen and floating window`() {
        assertTrue(antiBypassEngine.isProtectedSettingsPackage("com.miui.securitycenter"))
        assertTrue(antiBypassEngine.isAppInfoProtectionPage(listOf("Focus", "App info", "Uninstall"), "Focus"))
        assertTrue(antiBypassEngine.isDeviceAdminProtectionPage(listOf("Device admin apps", "Focus", "Deactivate"), "Focus"))

        val split = antiBypassEngine.detectWindowBypass(
            windows = listOf(
                SimpleWindowBounds("com.android.chrome", 1, 0, 0, 1080, 1200),
                SimpleWindowBounds("com.google.android.youtube", 1, 0, 1200, 1080, 2400),
            ),
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            ownPackageName = "com.focus.app",
        )
        assertEquals(WindowBypassType.SPLIT_SCREEN, split)

        val floating = antiBypassEngine.detectWindowBypass(
            windows = listOf(
                SimpleWindowBounds("com.instagram.android", 1, 100, 200, 700, 1100),
            ),
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            ownPackageName = "com.focus.app",
        )
        assertEquals(WindowBypassType.FLOATING_WINDOW, floating)
    }

    @Test
    fun websiteBlocker_detectBrowserShortFormFeatureMatchesPaths() {
        assertEquals(
            ShortsDetectionEngine.FEATURE_YOUTUBE_SHORTS,
            websiteEngine.detectBrowserShortFormFeature("m.youtube.com/shorts/xyz"),
        )
        assertEquals(
            ShortsDetectionEngine.FEATURE_YOUTUBE_SHORTS,
            websiteEngine.detectBrowserShortFormFeature("https://youtu.be/shorts/abc"),
        )
        assertEquals(
            ShortsDetectionEngine.FEATURE_INSTAGRAM_REELS,
            websiteEngine.detectBrowserShortFormFeature("instagram.com/reels/abc"),
        )
        assertEquals(
            ShortsDetectionEngine.FEATURE_FACEBOOK_REELS,
            websiteEngine.detectBrowserShortFormFeature("https://www.facebook.com/reel/123"),
        )
        assertEquals(
            ShortsDetectionEngine.FEATURE_SNAPCHAT_SPOTLIGHT,
            websiteEngine.detectBrowserShortFormFeature("snapchat.com/spotlight/1"),
        )
        assertNull(websiteEngine.detectBrowserShortFormFeature("https://www.youtube.com/watch?v=123"))
    }
}
