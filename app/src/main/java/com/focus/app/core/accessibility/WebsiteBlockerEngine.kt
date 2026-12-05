package com.focus.app.core.accessibility

import java.net.URI
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class BrowserUrlConfig(
    val packageName: String,
    val urlBarViewId: String,
    val editGuardViewId: String?,
    val isComposeTestTag: Boolean = false,
)

/**
 * Pure Kotlin port of Regain's 8-browser address-bar map (c.c / c.d) and
 * domain normalization (getWebsiteDomain + Lnt/a.y, P).
 */
@Singleton
class WebsiteBlockerEngine @Inject constructor() {

    val browsers: Map<String, BrowserUrlConfig> = listOf(
        BrowserUrlConfig(
            packageName = "com.android.chrome",
            urlBarViewId = "com.android.chrome:id/url_bar",
            editGuardViewId = "com.android.chrome:id/url_action_container",
        ),
        BrowserUrlConfig(
            packageName = "com.brave.browser",
            urlBarViewId = "com.brave.browser:id/url_bar",
            editGuardViewId = "com.brave.browser:id/url_action_container",
        ),
        BrowserUrlConfig(
            packageName = "com.microsoft.emmx",
            urlBarViewId = "com.microsoft.emmx:id/url_bar",
            editGuardViewId = "com.microsoft.emmx:id/url_action_container",
        ),
        BrowserUrlConfig(
            packageName = "com.opera.browser",
            urlBarViewId = "com.opera.browser:id/url_field",
            editGuardViewId = "com.opera.browser:id/right_state_button",
        ),
        BrowserUrlConfig(
            packageName = "com.duckduckgo.mobile.android",
            urlBarViewId = "com.duckduckgo.mobile.android:id/omnibarTextInput",
            editGuardViewId = "com.duckduckgo.mobile.android:id/clearTextButton",
        ),
        BrowserUrlConfig(
            packageName = "org.mozilla.firefox",
            urlBarViewId = "ADDRESSBAR_URL_BOX",
            editGuardViewId = null,
            isComposeTestTag = true,
        ),
        BrowserUrlConfig(
            packageName = "com.sec.android.app.sbrowser",
            urlBarViewId = "com.sec.android.app.sbrowser:id/location_bar_edit_text",
            editGuardViewId = null,
        ),
        BrowserUrlConfig(
            packageName = "com.zoho.primeum.stable",
            urlBarViewId = "com.zoho.primeum.stable:id/url_bar",
            editGuardViewId = null,
        ),
    ).associateBy { it.packageName }

    fun getBrowserConfig(packageName: String): BrowserUrlConfig? = browsers[packageName]

    fun extractRawUrlFromNodes(
        packageName: String,
        nodes: List<SimpleNode>,
        isTablet: Boolean = false,
    ): String? {
        val cfg = browsers[packageName] ?: return null

        if (cfg.editGuardViewId != null && !isTablet) {
            if (nodes.any { it.viewId == cfg.editGuardViewId && it.isVisible }) {
                return null // User is actively typing in URL bar
            }
        }

        val urlNode = nodes.firstOrNull { it.viewId == cfg.urlBarViewId } ?: return null
        return urlNode.text?.takeIf { it.isNotBlank() }
            ?: urlNode.contentDescription
                ?.trim()
                ?.split(" ")
                ?.firstOrNull()
                ?.trimEnd('.')
    }

    fun extractDomainFromNodes(
        packageName: String,
        nodes: List<SimpleNode>,
        isTablet: Boolean = false,
    ): String? {
        val raw = extractRawUrlFromNodes(packageName, nodes, isTablet) ?: return null
        return normalizeDomain(raw)
    }

    /**
     * Detects short-form video URLs (YouTube Shorts, Instagram Reels, Facebook Reels,
     * Snapchat Spotlight) inside mobile browsers like Chrome so browser Shorts are blocked
     * alongside native app blocking.
     */
    fun detectBrowserShortFormFeature(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT)
            ?.replaceFirst(Regex("^www\\."), "")
            ?.replaceFirst(Regex("^m\\."), "")
            ?: return null
        val path = uri.path?.lowercase(Locale.ROOT).orEmpty()

        return when {
            (host == "youtube.com" || host == "youtu.be") && path.contains("/shorts") ->
                ShortsDetectionEngine.FEATURE_YOUTUBE_SHORTS
            host == "instagram.com" && path.contains("/reel") ->
                ShortsDetectionEngine.FEATURE_INSTAGRAM_REELS
            host == "facebook.com" && path.contains("/reel") ->
                ShortsDetectionEngine.FEATURE_FACEBOOK_REELS
            host == "snapchat.com" && path.contains("/spotlight") ->
                ShortsDetectionEngine.FEATURE_SNAPCHAT_SPOTLIGHT
            else -> null
        }
    }

    fun normalizeDomain(rawText: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || !trimmed.contains('.')) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val host = runCatching { URI(withScheme).host }.getOrNull()?.lowercase(Locale.ROOT)
            ?: return null
        if (!host.contains('.')) return null
        return host
            .replaceFirst(Regex("^www\\."), "")
            .replaceFirst(Regex("^m\\."), "")
    }
}
