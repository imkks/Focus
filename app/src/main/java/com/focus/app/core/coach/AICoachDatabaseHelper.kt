package com.focus.app.core.coach

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.UsageDao
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads Regain's pre-packaged 732-row assets/AICoach.db locally and executes RegaCoachSelector.
 */
@Singleton
class AICoachDatabaseHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageDao: UsageDao,
    private val prefs: SharedPreferences,
    private val selector: RegaCoachSelector,
    private val gson: Gson,
) {

    private val copyMutex = Mutex()

    companion object {
        private const val LOCAL_DB_NAME = "ai_coach_local.db"
        private const val KEY_FIRST_OVERLAY_SHOWN = "FIRST_OVERLAY_SHOWN_KEY"
    }

    private suspend fun ensureDbFile(): File = copyMutex.withLock {
        val dbFile = context.getDatabasePath(LOCAL_DB_NAME)
        if (!dbFile.exists() || dbFile.length() == 0L) {
            dbFile.parentFile?.mkdirs()
            context.assets.open("AICoach.db").use { input ->
                dbFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        dbFile
    }

    suspend fun getCoachPromptForApp(
        appId: String,
        usageMins: Int,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        allowSmallResponses: Boolean = false,
        markFirstShown: Boolean = true,
    ): CoachSelectionResult = withContext(Dispatchers.IO) {
        val isFirstOverlay = !prefs.getBoolean(KEY_FIRST_OVERLAY_SHOWN, false)
        if (isFirstOverlay && markFirstShown) {
            prefs.edit().putBoolean(KEY_FIRST_OVERLAY_SHOWN, true).apply()
        }

        val timeBucket = selector.timeOfDayBucket(hourOfDay)
        val usageBucket = selector.usageMinutesBucket(usageMins)
        val appType = selector.appTypeForPackage(appId)
        val candidates = loadCandidateRows(timeBucket, usageBucket, appType, allowSmallResponses)

        val installedApps = usageDao.getAllInstalledApps()
        val appName = installedApps.firstOrNull { it.appId == appId }?.appName
            ?: resolvePackageLabel(appId)
            ?: appId.substringAfterLast('.')

        val installedNames = installedApps.associate { it.appId to it.appName }.toMutableMap()
        // Check CTA candidate packages directly against PackageManager so any installed app works even before sync
        RegaCoachSelector.ACTION_TYPE_MAPPED_APP_IDS.values.flatten().forEach { candidatePkg ->
            if (candidatePkg !in installedNames) {
                resolvePackageLabel(candidatePkg)?.let { label ->
                    installedNames[candidatePkg] = label
                }
            }
        }

        val todayUsageMap = usageDao.getTodayUsage().associate { it.appId to it.usageInMillis }
        val selected = selector.selectResponse(
            isFirstOverlay = isFirstOverlay,
            appId = appId,
            appName = appName,
            usageMins = usageMins,
            hourOfDay = hourOfDay,
            allowSmallResponses = allowSmallResponses,
            candidates = candidates,
            installedAppAvgUsageMs = todayUsageMap,
            installedAppNames = installedNames,
            gson = gson,
        )

        if (!selected.isWelcome && !selected.isMoneyPrompt) {
            incrementShownCount(selected.message)
        }
        selected
    }

    suspend fun loadCandidateRows(
        timeBucket: String,
        usageBucket: String,
        appType: String,
        allowSmallResponses: Boolean,
    ): List<AICoachRow> = withContext(Dispatchers.IO) {
        val dbFile = ensureDbFile()
        val rows = mutableListOf<AICoachRow>()
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        db.use { sqlite ->
            val lenClause = if (allowSmallResponses) "" else "AND ai_response_length > ${FocusDefaults.AI_COACH_SMALL_RESPONSE_LIMIT}"
            val sql = """
                SELECT app_type, usage_minutes_bucket, time_of_day_bucket, ai_response,
                       ai_response_length, ai_response_category, action_json
                FROM AICoachResponseData
                WHERE approved = 1
                  AND (time_of_day_bucket = ? OR time_of_day_bucket = '')
                  AND (usage_minutes_bucket = ? OR usage_minutes_bucket = '')
                  AND (app_type = ? OR app_type = '')
                  $lenClause
            """.trimIndent()
            sqlite.rawQuery(sql, arrayOf(timeBucket, usageBucket, appType)).use { c ->
                while (c.moveToNext()) {
                    rows.add(
                        AICoachRow(
                            appType = c.getString(0) ?: "",
                            usageMinutesBucket = c.getString(1) ?: "",
                            timeOfDayBucket = c.getString(2) ?: "",
                            aiResponse = c.getString(3) ?: "",
                            aiResponseLength = c.getInt(4),
                            aiResponseCategory = c.getString(5) ?: "",
                            actionJson = c.getString(6) ?: "",
                        ),
                    )
                }
            }
        }
        rows
    }

    suspend fun recordFeedback(aiResponse: String, liked: Boolean) = withContext(Dispatchers.IO) {
        val dbFile = ensureDbFile()
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        db.use { sqlite ->
            val col = if (liked) "user_liked_count" else "user_disliked_count"
            sqlite.execSQL(
                "UPDATE AICoachResponseData SET $col = $col + 1 WHERE ai_response = ?",
                arrayOf(aiResponse),
            )
        }
    }

    private suspend fun incrementShownCount(aiResponse: String) = withContext(Dispatchers.IO) {
        runCatching {
            val dbFile = ensureDbFile()
            val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            db.use { sqlite ->
                sqlite.execSQL(
                    "UPDATE AICoachResponseData SET user_shown_count = user_shown_count + 1 WHERE ai_response = ?",
                    arrayOf(aiResponse),
                )
            }
        }
    }

    private fun resolvePackageLabel(pkg: String): String? {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(pkg, PackageManager.MATCH_DEFAULT_ONLY)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrNull()
    }
}
