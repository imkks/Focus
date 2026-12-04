package com.focus.app.core.accessibility

import com.focus.app.core.config.FocusDefaults
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class ShortFormDetectionResult(
    val detected: Boolean,
    val featureId: String? = null,
    val matchedColumnX: Int? = null,
    val numbers: List<Double> = emptyList(),
)

/**
 * Pure Kotlin port of Regain's Shorts / Reels / Spotlight blocker (MyMonitorInAppBlockService):
 * - 15 packages (9 YouTube, 2 Instagram, 2 Snapchat, 2 Facebook)
 * - Right-edge >= 0.75 * maxRight column matching with >= 3 distinct action tokens & identical left px
 * - Instagram comment-drawer guard + Snapchat spotlight_container check
 * - Numeric reel counter extraction (K/M x1000) & scroll-diff tolerance (|a - b| <= 2)
 */
@Singleton
class ShortsDetectionEngine @Inject constructor() {

    companion object {
        const val FEATURE_YOUTUBE_SHORTS = "BLS"
        const val FEATURE_INSTAGRAM_REELS = "BLR"
        const val FEATURE_SNAPCHAT_SPOTLIGHT = "BSL"
        const val FEATURE_FACEBOOK_REELS = "BFBR"

        val INSTAGRAM_PACKAGES = setOf("com.instagram.android", "com.instagram.lite")
        val SNAPCHAT_PACKAGES = setOf("com.snapchat.android", "com.snap.android")
        val FACEBOOK_PACKAGES = setOf("com.facebook.katana", "com.facebook.lite")

        private val BASE_TOKENS = setOf(
            "like", "dislike", "comment", "share", "remix", "try remix",
            "like button", "view comments", "send", "whatsapp",
            "navigate to your reels", "reactions", "comments", "shares",
        )
        private val NUMBER_TOKEN_REGEX = Regex("^[-+]?\\d+(\\.\\d+)?")
        private val REEL_COUNT_REGEX = Regex("([0-9]+\\.?[0-9]*)(\\D*)")
    }

    fun featureIdForPackage(packageName: String): String? = when (packageName) {
        in FocusDefaults.YOUTUBE_PACKAGES -> FEATURE_YOUTUBE_SHORTS
        in INSTAGRAM_PACKAGES -> FEATURE_INSTAGRAM_REELS
        in SNAPCHAT_PACKAGES -> FEATURE_SNAPCHAT_SPOTLIGHT
        in FACEBOOK_PACKAGES -> FEATURE_FACEBOOK_REELS
        else -> null
    }

    fun detectShortForm(
        appId: String,
        spatialMap: SpatialGroupMap,
    ): ShortFormDetectionResult {
        val featureId = featureIdForPackage(appId)
            ?: return ShortFormDetectionResult(detected = false)

        val excludeMore = appId in FocusDefaults.YOUTUBE_PACKAGES
        val matchStrings = if (excludeMore) BASE_TOKENS else (BASE_TOKENS + "more")

        val excludedViewId = if (appId in INSTAGRAM_PACKAGES) {
            "com.instagram.android:id/layout_comment_thread_edittext"
        } else {
            null
        }
        val requiredViewId = if (appId in SNAPCHAT_PACKAGES) {
            "com.snapchat.android:id/0_resource_name_obfuscated"
        } else {
            null
        }
        val containerViewId = if (appId in SNAPCHAT_PACKAGES) {
            "com.snapchat.android:id/spotlight_container"
        } else {
            null
        }

        val columnKey = findTopShortContentMatchingGroupKey(
            spatialMap = spatialMap,
            matchStrings = matchStrings,
            minMatches = FocusDefaults.SHORTS_MIN_MATCHES,
            excludedViewId = excludedViewId,
            requiredViewId = requiredViewId,
            containerViewId = containerViewId,
        ) ?: return ShortFormDetectionResult(detected = false, featureId = featureId)

        if (columnKey < FocusDefaults.SHORTS_COLUMN_RIGHT_EDGE_RATIO * spatialMap.maxRight) {
            return ShortFormDetectionResult(detected = false, featureId = featureId)
        }

        val columnNodes = spatialMap.verticalGroup[columnKey].orEmpty()
        val numbers = extractNumbersFromReels(columnNodes)
        return ShortFormDetectionResult(
            detected = true,
            featureId = featureId,
            matchedColumnX = columnKey,
            numbers = numbers,
        )
    }

    private fun findTopShortContentMatchingGroupKey(
        spatialMap: SpatialGroupMap,
        matchStrings: Set<String>,
        minMatches: Int,
        excludedViewId: String?,
        requiredViewId: String?,
        containerViewId: String?,
    ): Int? {
        var bestKey: Int? = null
        var bestScore = 0
        val maxRight = spatialMap.maxRight

        // Instagram comment drawer check across all nodes
        if (excludedViewId != null) {
            val hasExcluded = spatialMap.verticalGroup.values.flatten().any { it.viewId == excludedViewId }
            if (hasExcluded) return null
        }

        for ((columnX, nodes) in spatialMap.verticalGroup) {
            if (requiredViewId != null) {
                val idCount = nodes.count { it.viewId == requiredViewId && it.text != null }
                val containerCount = if (containerViewId != null) {
                    nodes.count { it.viewId == containerViewId }
                } else {
                    1
                }
                if (idCount >= minMatches &&
                    columnX >= FocusDefaults.SHORTS_COLUMN_RIGHT_EDGE_RATIO * maxRight &&
                    containerCount > 0
                ) {
                    return columnX
                }
            }

            val distinctMatched = hashSetOf<String>()
            val matchedNodes = mutableListOf<SimpleNode>()

            for (node in nodes) {
                val raw = node.label ?: continue
                val tokens = raw.lowercase().trim().split(Regex("\\s+"))
                var matchedHere = false
                for (tok in tokens) {
                    if (tok in matchStrings) {
                        distinctMatched.add(tok)
                        matchedHere = true
                    } else if (NUMBER_TOKEN_REGEX.containsMatchIn(tok)) {
                        matchedHere = true
                    }
                }
                val loweredFull = raw.lowercase().trim()
                if (loweredFull in matchStrings) {
                    distinctMatched.add(loweredFull)
                    matchedHere = true
                }
                if (matchedHere) {
                    matchedNodes.add(node)
                }
            }

            if (distinctMatched.size >= minMatches && matchedNodes.isNotEmpty()) {
                val allOnScreen = matchedNodes.all { it.left in 0 until maxRight && it.right > 0 }
                val alignedLeft = matchedNodes.map { it.left }.toSet().size == 1
                if (allOnScreen && alignedLeft && distinctMatched.size > bestScore) {
                    bestScore = distinctMatched.size
                    bestKey = columnX
                }
            }
        }
        return bestKey
    }

    /**
     * Extracts numeric counts (handling K/M suffixes x1000) for EASY-mode scroll detection.
     */
    fun extractNumbersFromReels(nodes: List<SimpleNode>): List<Double> {
        val result = mutableListOf<Double>()
        for (node in nodes) {
            val raw = node.label?.replace(",", "") ?: continue
            val match = REEL_COUNT_REGEX.find(raw) ?: continue
            val base = match.groupValues[1].toDoubleOrNull() ?: continue
            val suffix = match.groupValues[2].trim()
            val multiplier = if (suffix.isNotEmpty() &&
                (suffix[0].equals('k', ignoreCase = true) || suffix[0].equals('m', ignoreCase = true) || raw.contains("."))
            ) {
                if (suffix[0].equals('m', ignoreCase = true)) 1_000_000.0 else 1_000.0
            } else {
                1.0
            }
            result.add(base * multiplier)
        }
        return result
    }

    /**
     * Exact port of checkIfScrolled: tolerates live like-count ticks with |a - b| <= 2.
     */
    fun hasScrolled(lastNumbers: List<Double>, currentNumbers: List<Double>): Boolean {
        if (lastNumbers.isEmpty() && currentNumbers.isEmpty()) return false
        val lastSet = lastNumbers.toSet()
        val currSet = currentNumbers.toSet()
        val currentOnly = currSet - lastSet
        val lastOnly = lastSet - currSet

        if (currentOnly.isEmpty() && lastOnly.isEmpty()) return false
        if (currentOnly.isNotEmpty() && lastOnly.isEmpty()) return true
        if (lastOnly.isNotEmpty() && currentOnly.isEmpty()) return true

        val smaller = if (currentOnly.size <= lastOnly.size) currentOnly else lastOnly
        val larger = if (currentOnly.size <= lastOnly.size) lastOnly else currentOnly
        return !smaller.all { s -> larger.any { l -> abs(s - l) <= 2.0 } }
    }
}
