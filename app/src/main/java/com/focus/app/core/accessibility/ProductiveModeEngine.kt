package com.focus.app.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedYouTubeChannel(
    val channelName: String?,
    val handles: List<String>,
)

/**
 * Pure Kotlin port of Regain's YouTube & Browser Productive (Study) Mode heuristics:
 * - isYTHomePage (EXPLORE_MENU / HOME_TAB_SELECTED)
 * - isYouTubeMiniPlayerVisible & isAdVisible
 * - 3-pass YouTube channel & @handle extraction (findYTChannelName + extractAllHandles)
 */
@Singleton
class ProductiveModeEngine @Inject constructor() {

    companion object {
        private val MINI_PLAYER_IDS = setOf(
            "com.google.android.youtube:id/floaty_bar_controls_view",
            "com.google.android.youtube:id/floaty_close_button",
            "com.google.android.youtube:id/floaty_play_pause_button",
            "com.google.android.youtube:id/modern_miniplayer_close",
        )
        private val AD_MARKERS = setOf(
            "skip ad", "skip ads", "visit advertiser", "close ad panel", "sponsored", "ads by google",
        )
        private val HANDLE_REGEX = Regex("@[A-Za-z0-9_.\\-]{1,50}")
        private val HANDLE_LINE_REGEX = Regex("^(@\\S+)(?: \\+\\d+)?$")
        private val SUBSCRIBE_TO_REGEX = Regex("^Subscribe to (.+)$", RegexOption.IGNORE_CASE)
        private val TIMESTAMP_TOKENS = listOf("hours", "hour", "minutes", "minute", "second", "seconds", "ago", "\u2022")
    }

    fun isYouTubeHomePage(spatialMap: SpatialGroupMap, nodes: List<SimpleNode>): Boolean {
        val hasExploreMenu = nodes.any {
            it.label?.equals("explore menu", ignoreCase = true) == true
        }
        if (hasExploreMenu) return true

        return spatialMap.hasYoutubeLogo &&
            spatialMap.isYTHomePivotSelected == true &&
            spatialMap.isYTFirstTopTabSelected != false
    }

    fun isYouTubeMiniPlayerVisible(nodes: List<SimpleNode>): Boolean {
        return nodes.any { it.isVisible && it.viewId in MINI_PLAYER_IDS }
    }

    fun isAdVisible(nodes: List<SimpleNode>): Boolean {
        return nodes.any { node ->
            val text = node.label?.lowercase()?.trim() ?: return@any false
            AD_MARKERS.any { marker -> text.contains(marker) }
        }
    }

    fun extractAllHandles(nodes: List<SimpleNode>): List<String> {
        val handles = linkedSetOf<String>()
        for (node in nodes) {
            val text = node.text
            if (!text.isNullOrBlank()) {
                HANDLE_REGEX.findAll(text).forEach { handles.add(it.value) }
            }
            val desc = node.contentDescription
            if (!desc.isNullOrBlank()) {
                HANDLE_REGEX.findAll(desc).forEach { handles.add(it.value) }
            }
        }
        return handles.toList()
    }

    fun extractYouTubeChannel(
        nodes: List<SimpleNode>,
        isVideoPage: Boolean,
    ): ExtractedYouTubeChannel {
        val allHandles = extractAllHandles(nodes)
        var channelName: String? = null

        // Pass A: exact @handle or "Subscribe to <channel>"
        for (node in nodes) {
            val desc = node.contentDescription ?: ""
            if (desc.equals("Action menu", ignoreCase = true)) continue

            val text = node.text?.trim().orEmpty()
            if (isVideoPage && desc.isNotBlank()) {
                val subMatch = SUBSCRIBE_TO_REGEX.find(desc.trim())
                if (subMatch != null) {
                    channelName = subMatch.groupValues[1].trim()
                    break
                }
            }
            if (text.isNotEmpty() && text == desc.trim() && text.startsWith("@") && !text.contains(" ")) {
                channelName = text
                break
            }
        }

        // Pass B: row containing @handle + "views" + "more"
        if (channelName == null) {
            val hasViews = nodes.any { it.label?.contains("views", ignoreCase = true) == true }
            val hasMore = nodes.any { it.label?.contains("more", ignoreCase = true) == true }
            if (hasViews && hasMore) {
                for (node in nodes) {
                    val t = node.text?.trim() ?: continue
                    val d = node.contentDescription?.trim() ?: ""
                    if (t == d && t.length <= 50) {
                        val m = HANDLE_LINE_REGEX.find(t)
                        if (m != null) {
                            channelName = m.groupValues[1]
                            break
                        }
                    }
                }
            }
        }

        // Pass C: visible text near Subscribe button / ImageView avatar
        if (channelName == null) {
            val subscribeIdx = nodes.indexOfFirst { node ->
                val lbl = node.label?.lowercase()?.trim().orEmpty()
                lbl.startsWith("subscrib") || lbl.startsWith("unsubscrib")
            }
            if (subscribeIdx > 0) {
                for (i in (subscribeIdx - 1) downTo maxOf(0, subscribeIdx - 6)) {
                    val candidate = nodes[i]
                    if (!candidate.isVisible) continue
                    val lbl = candidate.label?.trim() ?: continue
                    val lower = lbl.lowercase()
                    if (lbl.length in 2..60 && TIMESTAMP_TOKENS.none { lower.contains(it) }) {
                        channelName = lbl
                        break
                    }
                }
            }
        }

        return ExtractedYouTubeChannel(
            channelName = channelName,
            handles = allHandles,
        )
    }

    fun matchesAllowedKeywords(
        nodes: List<SimpleNode>,
        allowedKeywords: List<String>,
    ): Boolean {
        if (allowedKeywords.isEmpty()) return false
        val normalized = allowedKeywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (normalized.isEmpty()) return false
        return nodes.any { node ->
            val lbl = node.label?.lowercase() ?: return@any false
            normalized.any { kw -> lbl.contains(kw) }
        }
    }
}
