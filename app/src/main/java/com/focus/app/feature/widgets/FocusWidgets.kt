package com.focus.app.feature.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.focus.app.MainActivity
import com.focus.app.R
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.dao.PhoneUnlockDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.streak.DailyFocusSummary
import com.focus.app.core.streak.StudyGoalBackfillEngine
import com.focus.app.core.streak.StudyStreakEngine
import com.focus.app.core.usage.AppCategory
import com.focus.app.core.usage.UsageSyncManager
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.core.widgets.StudyGoalWidgetStateEngine
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WidgetContent(
    val title: String,
    val metric: String,
    val subtitle: String,
    val accentColor: Int = 0xFF34D399.toInt(),
    val progressPercent: Int? = null,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface FocusWidgetEntryPoint {
    fun usageDao(): UsageDao
    fun usageSyncManager(): UsageSyncManager
    fun focusDao(): FocusDao
    fun growthDao(): GrowthDao
    fun phoneUnlockDao(): PhoneUnlockDao
    fun backfillEngine(): StudyGoalBackfillEngine
    fun streakEngine(): StudyStreakEngine
    fun studyGoalWidgetStateEngine(): StudyGoalWidgetStateEngine
}

abstract class BaseFocusWidgetProvider : AppWidgetProvider() {

    protected abstract suspend fun loadContent(
        context: Context,
        ep: FocusWidgetEntryPoint,
    ): WidgetContent

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        val ep = EntryPointAccessors.fromApplication(
            context.applicationContext,
            FocusWidgetEntryPoint::class.java,
        )
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val content = runCatching { loadContent(context, ep) }
                    .getOrElse { WidgetContent("Focus", "--", "Tap to open Focus") }
                val clickPi = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_focus_card).apply {
                        setTextViewText(R.id.widget_title, content.title)
                        setTextColor(R.id.widget_title, content.accentColor)
                        setTextViewText(R.id.widget_metric, content.metric)
                        setTextViewText(R.id.widget_subtitle, content.subtitle)
                        setViewVisibility(
                            R.id.widget_subtitle,
                            android.view.View.VISIBLE,
                        )
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            setColorStateList(
                                R.id.widget_progress,
                                "setProgressTintList",
                                android.content.res.ColorStateList.valueOf(content.accentColor),
                            )
                        }
                        if (content.progressPercent != null) {
                            setViewVisibility(R.id.widget_progress, android.view.View.VISIBLE)
                            setProgressBar(R.id.widget_progress, 100, content.progressPercent.coerceIn(0, 100), false)
                        } else {
                            setViewVisibility(R.id.widget_progress, android.view.View.GONE)
                        }
                        setOnClickPendingIntent(R.id.widget_root, clickPi)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class UsageWidgetReceiverV1 : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val rows = ep.usageDao().getResolvedTodayUsage()
        val totalMs = rows.filter { it.category != AppCategory.IGNORE_APP_USAGE.raw }.sumOf { it.usageInMillis }
        val distractingMs = rows.filter { it.category == AppCategory.DISTRACTING.raw }.sumOf { it.usageInMillis }
        return WidgetContent(
            title = "Screen Time Today",
            metric = formatDurationMillis(totalMs),
            subtitle = "Distracting: ${formatDurationMillis(distractingMs)}",
            accentColor = 0xFFFB7185.toInt(),
            progressPercent = if (totalMs > 0L) ((distractingMs * 100L) / totalMs).toInt() else 0,
        )
    }
}

class UsageWidgetReceiverSmallV1 : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val rows = ep.usageDao().getResolvedTodayUsage()
        val totalMs = rows.filter { it.category != AppCategory.IGNORE_APP_USAGE.raw }.sumOf { it.usageInMillis }
        return WidgetContent(
            title = "Screen Time",
            metric = formatDurationMillis(totalMs),
            subtitle = "Today",
            accentColor = 0xFFFB7185.toInt(),
        )
    }
}

class FocusWidgetReceiverV1 : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val netMs = ep.focusDao().getTotalNetFocusForDate(todayKey)
        val isActive = ep.focusDao().getActiveSession() != null
        return WidgetContent(
            title = "Focus Today",
            metric = formatDurationMillis(netMs),
            subtitle = if (isActive) "Session in progress" else "Tap to start timer",
            accentColor = 0xFF34D399.toInt(),
        )
    }
}

class StudyCalendarWidgetReceiverV1 : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val now = System.currentTimeMillis()
        val todayEpoch = ep.backfillEngine().epochDayFromMillis(now)
        val monthRows = ep.growthDao().getCompletedDailySessionStats()
            .filter { row -> ep.backfillEngine().epochDayFromMillis(row.dayStartMs) >= todayEpoch - 29L }
        val activeDays = monthRows.map { ep.backfillEngine().epochDayFromMillis(it.dayStartMs) }.distinct().size
        return WidgetContent(
            title = "Study Calendar",
            metric = "$activeDays / 30 days",
            subtitle = "Last 30 days active",
            accentColor = 0xFF38BDF8.toInt(),
            progressPercent = (activeDays * 100) / 30,
        )
    }
}

class PhoneUnlockCountWidgetReceiverV1 : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val now = System.currentTimeMillis()
        val start = ep.usageSyncManager().startOfDayMillis(now)
        val unlocks = ep.phoneUnlockDao().getUnlockCountBetween(start, now)
        return WidgetContent(
            title = "Phone Unlocks",
            metric = "$unlocks",
            subtitle = "Unlocked today",
            accentColor = 0xFF818CF8.toInt(),
        )
    }
}

open class BaseGoalWidgetReceiver(private val titlePrefix: String) : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        val todayMins = (ep.focusDao().getTotalNetFocusForDate(todayKey) / 60_000L).toInt()
        val goalMins = ep.focusDao().getConfig()?.dailyStudyGoalMins ?: 120
        val isFocusing = ep.focusDao().getActiveSession() != null
        val stats = ep.growthDao().getCompletedDailySessionStats()
        val lastDay = stats.maxOfOrNull { ep.backfillEngine().epochDayFromMillis(it.dayStartMs) }
        val todayEpoch = ep.backfillEngine().epochDayFromMillis(now)
        val daysSinceLast = if (lastDay == null) 99 else (todayEpoch - lastDay).toInt().coerceAtLeast(0)

        val state = ep.studyGoalWidgetStateEngine().resolveState(
            isFocusing = isFocusing,
            dailyGoalMins = goalMins,
            todayFocusMins = todayMins,
            hourOfDay = hour,
            hasEverFocused = stats.isNotEmpty() || todayMins > 0,
            daysSinceLastFocus = daysSinceLast,
        )
        return WidgetContent(
            title = titlePrefix,
            metric = ep.studyGoalWidgetStateEngine().headlineFor(state),
            subtitle = "${todayMins}m / ${goalMins}m goal",
            progressPercent = if (goalMins > 0) ((todayMins * 100) / goalMins).coerceIn(0, 100) else 0,
        )
    }
}

class StudyGoalWidgetReceiverV1 : BaseGoalWidgetReceiver("Study Goal")
class RegaGoalWidgetReceiverV1 : BaseGoalWidgetReceiver("Rega Goal")

open class BaseStreakWidgetReceiver(private val compact: Boolean) : BaseFocusWidgetProvider() {
    override suspend fun loadContent(context: Context, ep: FocusWidgetEntryPoint): WidgetContent {
        val rows = ep.growthDao().getCompletedDailySessionStats()
        val grouped = mutableMapOf<Long, MutableMap<Long, Long>>()
        for (row in rows) {
            val d = ep.backfillEngine().epochDayFromMillis(row.dayStartMs)
            val m = grouped.getOrPut(d) { mutableMapOf() }
            m[row.sessionId] = (m[row.sessionId] ?: 0L) + row.netFocusMs
        }
        val summaries = grouped.mapValues { (d, sessions) ->
            DailyFocusSummary(d, sessions.values.maxOrNull() ?: 0L, sessions.values.sum())
        }
        val todayEpoch = ep.backfillEngine().epochDayFromMillis(System.currentTimeMillis())
        val snap = ep.streakEngine().computeStreak(summaries, todayEpoch)
        return WidgetContent(
            title = "Study Streak",
            metric = "${snap.currentStreak} day${if (snap.currentStreak == 1) "" else "s"}",
            subtitle = if (compact) "Best: ${snap.longestStreak}d" else "Freezes left: ${snap.freezesLeftThisWeek}/2",
            accentColor = 0xFFF5B74F.toInt(),
        )
    }
}

class StudyStreakWidgetReceiverSmallV1 : BaseStreakWidgetReceiver(compact = true)
class StudyStreakWidgetReceiverMediumV1 : BaseStreakWidgetReceiver(compact = false)

object FocusWidgetUpdater {
    private val providerClasses = listOf(
        UsageWidgetReceiverV1::class.java,
        UsageWidgetReceiverSmallV1::class.java,
        FocusWidgetReceiverV1::class.java,
        StudyCalendarWidgetReceiverV1::class.java,
        PhoneUnlockCountWidgetReceiverV1::class.java,
        StudyGoalWidgetReceiverV1::class.java,
        RegaGoalWidgetReceiverV1::class.java,
        StudyStreakWidgetReceiverSmallV1::class.java,
        StudyStreakWidgetReceiverMediumV1::class.java,
    )

    fun refreshAll(context: Context) {
        runCatching {
            val mgr = android.appwidget.AppWidgetManager.getInstance(context)
            providerClasses.forEach { cls ->
                val ids = mgr.getAppWidgetIds(android.content.ComponentName(context, cls))
                if (ids.isNotEmpty()) {
                    val intent = android.content.Intent(context, cls).apply {
                        action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
