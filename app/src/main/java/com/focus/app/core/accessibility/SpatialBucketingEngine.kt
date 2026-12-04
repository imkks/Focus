package com.focus.app.core.accessibility

import com.focus.app.core.config.FocusDefaults
import java.util.TreeMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

data class SimpleNode(
    val viewId: String? = null,
    val className: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val isSelected: Boolean = false,
    val isVisible: Boolean = true,
) {
    val label: String?
        get() = text?.takeIf { it.isNotBlank() } ?: contentDescription?.takeIf { it.isNotBlank() }
}

data class SpatialGroupMap(
    val verticalGroup: Map<Int, List<SimpleNode>>,
    val horizontalGroup: Map<Int, List<SimpleNode>>,
    val maxRight: Int,
    val isVideoPage: Boolean,
    val hasYoutubeLogo: Boolean,
    val isYTHomePivotSelected: Boolean?,
    val isYTFirstTopTabSelected: Boolean?,
)

/**
 * Pure Kotlin port of Regain's spatial coordinate bucketing (convertToHashMap + getMergedHashMap):
 * - Caps at MAX_TREE_WALK_NODES (2000)
 * - Groups by verticalMidpoint (or left) and horizontalMidpoint
 * - Merges adjacent TreeMap keys within 10px under first cluster key
 * - Extracts the 4 YouTube UI flags during tree walk
 */
@Singleton
class SpatialBucketingEngine @Inject constructor() {

    fun buildSpatialMap(
        nodes: List<SimpleNode>,
        screenWidthPx: Int,
        windowRightPx: Int = screenWidthPx,
        useLeftAnchor: Boolean = false,
        pivotFirstButtonSelected: Boolean? = null,
    ): SpatialGroupMap {
        val rawVertical = TreeMap<Int, MutableList<SimpleNode>>()
        val rawHorizontal = TreeMap<Int, MutableList<SimpleNode>>()

        var treeMaxRight = 0
        var isVideoPage = false
        var hasYoutubeLogo = false
        var isYTHomePivotSelected = pivotFirstButtonSelected
        var isYTFirstTopTabSelected: Boolean? = null

        val capped = if (nodes.size > FocusDefaults.MAX_TREE_WALK_NODES) {
            nodes.subList(0, FocusDefaults.MAX_TREE_WALK_NODES)
        } else {
            nodes
        }

        for (node in capped) {
            treeMaxRight = max(treeMaxRight, node.right)
            val vKey = if (useLeftAnchor) {
                node.left
            } else {
                java.lang.Math.rint((node.left + node.right) / 2.0).toInt()
            }
            val hKey = java.lang.Math.rint((node.top + node.bottom) / 2.0).toInt()
            rawVertical.getOrPut(vKey) { mutableListOf() }.add(node)
            rawHorizontal.getOrPut(hKey) { mutableListOf() }.add(node)

            when (node.viewId) {
                "com.google.android.youtube:id/watch_panel_scrim" -> isVideoPage = true
                "com.google.android.youtube:id/logo",
                "com.google.android.youtube:id/youtube_logo" -> if (node.isVisible) hasYoutubeLogo = true
                "com.google.android.youtube:id/pivot_bar" -> if (node.isVisible && isYTHomePivotSelected == null) {
                    isYTHomePivotSelected = node.isSelected
                }
                "com.google.android.youtube:id/tabs_bar_text_tab_view" -> if (isYTFirstTopTabSelected == null) {
                    isYTFirstTopTabSelected = node.isSelected
                }
            }
        }

        val verticalMerged = if (useLeftAnchor) rawVertical else mergeAdjacentKeys(rawVertical)
        val horizontalMerged = mergeAdjacentKeys(rawHorizontal)
        val maxRight = min(treeMaxRight, max(windowRightPx, screenWidthPx)).coerceAtLeast(1)

        return SpatialGroupMap(
            verticalGroup = verticalMerged,
            horizontalGroup = horizontalMerged,
            maxRight = maxRight,
            isVideoPage = isVideoPage,
            hasYoutubeLogo = hasYoutubeLogo,
            isYTHomePivotSelected = isYTHomePivotSelected,
            isYTFirstTopTabSelected = isYTFirstTopTabSelected,
        )
    }

    private fun mergeAdjacentKeys(sortedMap: TreeMap<Int, MutableList<SimpleNode>>): Map<Int, List<SimpleNode>> {
        if (sortedMap.isEmpty()) return emptyMap()
        val result = linkedMapOf<Int, MutableList<SimpleNode>>()
        var anchorKey: Int? = null

        for ((key, list) in sortedMap) {
            val currentAnchor = anchorKey
            if (currentAnchor == null || (key - currentAnchor) > FocusDefaults.SPATIAL_MERGE_THRESHOLD_PX) {
                anchorKey = key
                result[key] = list.toMutableList()
            } else {
                result.getOrPut(currentAnchor) { mutableListOf() }.addAll(list)
            }
        }
        return result
    }
}
