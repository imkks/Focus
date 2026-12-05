package com.focus.app.core.monitor

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Shared native WindowManager overlay controller for ActiveBlocksFloatingButton,
 * FTOverlayService, and PMFloatingButtonService pills.
 */
@Singleton
class OverlayWindowManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private data class AttachedPill(
        val view: View,
        val wm: WindowManager,
        val params: WindowManager.LayoutParams,
        @Volatile var onTap: () -> Unit,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val attachedPills = ConcurrentHashMap<String, AttachedPill>()
    private val pillGenerations = ConcurrentHashMap<String, Long>()
    private val savedPositions = ConcurrentHashMap<String, Pair<Int, Int>>()

    @Volatile
    var accessibilityWindowManager: WindowManager? = null

    fun canDrawAppOverlay(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    fun showFloatingPill(
        key: String,
        title: String,
        subtitle: String? = null,
        accentColorHex: String = "#34D399",
        gravity: Int = Gravity.TOP or Gravity.END,
        xOffsetDp: Int = 14,
        yOffsetDp: Int = 96,
        onTap: () -> Unit,
    ) {
        val generation = pillGenerations.merge(key, 1L, Long::plus) ?: 1L
        mainHandler.post {
            if ((pillGenerations[key] ?: 0L) != generation) return@post
            val wm = accessibilityWindowManager
                ?: if (canDrawAppOverlay()) {
                    context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                } else {
                    null
                }
                ?: return@post

            val existing = attachedPills[key]
            if (existing != null && existing.wm === wm) {
                existing.onTap = onTap
                existing.view.findViewWithTag<TextView>("pill_title")?.text = title
                existing.view.findViewWithTag<TextView>("pill_subtitle")?.apply {
                    text = subtitle.orEmpty()
                    visibility = if (subtitle.isNullOrBlank()) View.GONE else View.VISIBLE
                }
                return@post
            }

            // Remove any prior instance from a different WindowManager synchronously before adding.
            removePillNow(key)

            val density = context.resources.displayMetrics.density
            val accentColor = runCatching { Color.parseColor(accentColorHex) }.getOrDefault(0xFF34D399.toInt())

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(
                    (14 * density).toInt(),
                    (9 * density).toInt(),
                    (14 * density).toInt(),
                    (9 * density).toInt(),
                )
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 999f * density
                    setColor(0xEE141923.toInt())
                    setStroke((1.5f * density).toInt(), accentColor)
                }
                elevation = 8f * density
            }

            val titleView = TextView(context).apply {
                tag = "pill_title"
                text = title
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            container.addView(titleView)

            val subView = TextView(context).apply {
                tag = "pill_subtitle"
                text = subtitle.orEmpty()
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                visibility = if (subtitle.isNullOrBlank()) View.GONE else View.VISIBLE
            }
            container.addView(subView)

            val windowType = if (accessibilityWindowManager != null && wm === accessibilityWindowManager) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val initialPos = savedPositions[key]
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                this.gravity = gravity
                x = initialPos?.first ?: (xOffsetDp * density).toInt()
                y = initialPos?.second ?: (yOffsetDp * density).toInt()
            }

            var downX = 0f
            var downY = 0f
            var initX = params.x
            var initY = params.y
            container.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        initX = params.x
                        initY = params.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downX).toInt()
                        val dy = (event.rawY - downY).toInt()
                        val dm = context.resources.displayMetrics
                        val maxX = (dm.widthPixels - v.width).coerceAtLeast(0)
                        val maxY = (dm.heightPixels - v.height).coerceAtLeast(0)
                        val rawX = if ((gravity and Gravity.END) == Gravity.END) initX - dx else initX + dx
                        val rawY = if ((gravity and Gravity.BOTTOM) == Gravity.BOTTOM) initY - dy else initY + dy
                        params.x = rawX.coerceIn(0, maxX)
                        params.y = rawY.coerceIn(0, maxY)
                        savedPositions[key] = params.x to params.y
                        runCatching { wm.updateViewLayout(v, params) }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        savedPositions[key] = params.x to params.y
                        if (abs(event.rawX - downX) < 12f * density && abs(event.rawY - downY) < 12f * density) {
                            (attachedPills[key]?.onTap ?: onTap).invoke()
                        }
                        true
                    }
                    else -> false
                }
            }

            runCatching {
                wm.addView(container, params)
                attachedPills[key] = AttachedPill(container, wm, params, onTap)
            }
        }
    }

    fun dismissFloatingPill(key: String) {
        val generation = pillGenerations.merge(key, 1L, Long::plus) ?: 1L
        mainHandler.post {
            if ((pillGenerations[key] ?: 0L) == generation) {
                removePillNow(key)
            }
        }
    }

    private fun removePillNow(key: String) {
        val pill = attachedPills.remove(key) ?: return
        runCatching {
            if (pill.view.isAttachedToWindow) {
                pill.wm.removeViewImmediate(pill.view)
            } else {
                pill.wm.removeView(pill.view)
            }
        }
    }

    fun dismissAll() {
        attachedPills.keys.toList().forEach(::dismissFloatingPill)
    }
}
