package com.focus.app.core.coach

import com.focus.app.core.config.FocusDefaults
import com.google.gson.Gson
import java.util.Random
import javax.inject.Inject
import javax.inject.Singleton

data class AICoachRow(
    val appType: String,
    val usageMinutesBucket: String,
    val timeOfDayBucket: String,
    val aiResponse: String,
    val aiResponseLength: Int,
    val aiResponseCategory: String,
    val actionJson: String,
)

data class CoachAction(
    val type: String,
    val text: String,
    val link: String,
    val resolvedPackage: String? = null,
    val resolvedAppName: String? = null,
)

data class CoachSelectionResult(
    val message: String,
    val category: String,
    val isWelcome: Boolean,
    val isMoneyPrompt: Boolean,
    val action: CoachAction?,
)

/**
 * Pure JVM port of Regain's Rega AI Coach response selector (H0/n, G0/e, D0/a, Us/e, hu.1/d, H0/l).
 */
@Singleton
class RegaCoachSelector @Inject constructor() {

    private data class RawActionJson(
        val type: String = "",
        val text: String = "",
        val link: String = "",
    )

    companion object {
        val SOCIAL_MEDIA_APP_IDS = setOf(
            "com.instagram.android",
            "com.instagram.lite",
            "com.instagram.barcelona",
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.facebook.katana",
            "com.facebook.lite",
            "com.snapchat.android",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.linkedin.android",
        )

        val ACTION_TYPE_MAPPED_APP_IDS: Map<String, List<String>> = mapOf(
            "notes_app" to listOf(
                "com.google.android.keep",
                "md.obsidian",
                "notion.id",
                "com.samsung.android.app.notes",
                "com.evernote",
                "com.microsoft.office.onenote",
            ),
            "reading_app" to listOf(
                "com.amazon.kindle",
                "com.google.android.apps.books",
                "org.readera",
                "com.flyersoft.moonreader",
            ),
            "music_app" to listOf(
                "com.spotify.music",
                "com.google.android.apps.youtube.music",
                "com.apple.android.music",
            ),
            "meditation_app" to listOf(
                "com.getsomeheadspace.android",
                "com.calm.android",
                "com.meditofoundation.medito",
            ),
            "study_app" to listOf(
                "com.ichi2.anki",
                "com.duolingo",
                "org.khanacademy.android",
            ),
        )
    }

    fun timeOfDayBucket(hourOfDay: Int): String {
        return when (hourOfDay) {
            in FocusDefaults.AI_COACH_MORNING_HOURS -> "morning"
            in FocusDefaults.AI_COACH_EVENING_HOURS -> "evening"
            in FocusDefaults.AI_COACH_NIGHT_HOURS -> "night"
            else -> ""
        }
    }

    fun usageMinutesBucket(usageMins: Int): String {
        return when {
            usageMins in FocusDefaults.AI_COACH_LOW_MIN..FocusDefaults.AI_COACH_LOW_MAX -> "low"
            usageMins > FocusDefaults.AI_COACH_HIGH_MIN && usageMins < FocusDefaults.AI_COACH_HIGH_MAX -> "high"
            else -> ""
        }
    }

    fun appTypeForPackage(appId: String): String {
        return if (appId in SOCIAL_MEDIA_APP_IDS) "social_media" else ""
    }

    fun selectResponse(
        isFirstOverlay: Boolean,
        appId: String,
        appName: String,
        usageMins: Int,
        hourOfDay: Int,
        allowSmallResponses: Boolean,
        candidates: List<AICoachRow>,
        installedAppAvgUsageMs: Map<String, Long>,
        installedAppNames: Map<String, String>,
        gson: Gson = Gson(),
        random: Random = Random(),
    ): CoachSelectionResult {
        if (isFirstOverlay) {
            return CoachSelectionResult(
                message = "Hi! I'm Rega, your focus companion. Let's keep this check-in intentional before you dive in.",
                category = "welcome",
                isWelcome = true,
                isMoneyPrompt = false,
                action = null,
            )
        }

        val timeBucket = timeOfDayBucket(hourOfDay)
        val usageBucket = usageMinutesBucket(usageMins)
        val appType = appTypeForPackage(appId)

        val filtered = candidates.filter { row ->
            val timeOk = row.timeOfDayBucket.isEmpty() || row.timeOfDayBucket == timeBucket
            val usageOk = row.usageMinutesBucket.isEmpty() || row.usageMinutesBucket == usageBucket
            val typeOk = row.appType.isEmpty() || row.appType == appType
            val lenOk = allowSmallResponses || row.aiResponseLength > FocusDefaults.AI_COACH_SMALL_RESPONSE_LIMIT
            timeOk && usageOk && typeOk && lenOk
        }

        val pool = filtered.toMutableList()
        if (usageBucket == "high" && pool.isNotEmpty()) {
            val moneyCopies = (pool.size * FocusDefaults.AI_COACH_MONEY_PROMPT_WEIGHT).toInt().coerceAtLeast(1)
            val moneyMsg = "You've already spent ${usageMins}m on $appName today — worth ₹${usageMins * 10} of your attention. Want to reclaim it?"
            val moneyRow = AICoachRow(
                appType = appType,
                usageMinutesBucket = "high",
                timeOfDayBucket = timeBucket,
                aiResponse = moneyMsg,
                aiResponseLength = moneyMsg.length,
                aiResponseCategory = "money_prompt",
                actionJson = "",
            )
            repeat(moneyCopies) { pool.add(moneyRow) }
        }

        if (pool.isEmpty()) {
            return CoachSelectionResult(
                message = "Pause for a breath — is opening $appName what you planned right now?",
                category = "fallback",
                isWelcome = false,
                isMoneyPrompt = false,
                action = null,
            )
        }

        pool.shuffle(random)

        for (row in pool) {
            if (row.aiResponseCategory == "money_prompt") {
                return CoachSelectionResult(
                    message = row.aiResponse,
                    category = row.aiResponseCategory,
                    isWelcome = false,
                    isMoneyPrompt = true,
                    action = null,
                )
            }
            val resolvedAction = resolveAction(row.actionJson, installedAppAvgUsageMs, installedAppNames, gson)
            if (resolvedAction == null && row.actionJson.isNotBlank() && row.actionJson.contains("\"text\":\"\"") .not()) {
                // Skip row whose CTA requires an app not installed
                val parsed = runCatching { gson.fromJson(row.actionJson, RawActionJson::class.java) }.getOrNull()
                if (parsed != null && parsed.text.isNotBlank() && parsed.link.isBlank()) {
                    continue
                }
            }
            return CoachSelectionResult(
                message = row.aiResponse,
                category = row.aiResponseCategory,
                isWelcome = false,
                isMoneyPrompt = false,
                action = resolvedAction,
            )
        }

        val first = pool.first()
        return CoachSelectionResult(
            message = first.aiResponse,
            category = first.aiResponseCategory,
            isWelcome = false,
            isMoneyPrompt = first.aiResponseCategory == "money_prompt",
            action = null,
        )
    }

    private fun resolveAction(
        actionJson: String,
        installedAppAvgUsageMs: Map<String, Long>,
        installedAppNames: Map<String, String>,
        gson: Gson,
    ): CoachAction? {
        if (actionJson.isBlank()) return null
        val raw = runCatching { gson.fromJson(actionJson, RawActionJson::class.java) }.getOrNull() ?: return null
        if (raw.text.isBlank()) return null
        if (raw.link.isNotBlank()) {
            return CoachAction(type = raw.type, text = raw.text, link = raw.link)
        }
        val candidatePackages = ACTION_TYPE_MAPPED_APP_IDS[raw.type].orEmpty()
        val installedMatches = candidatePackages.filter { it in installedAppNames }
        if (installedMatches.isEmpty()) return null

        val bestPkg = installedMatches.maxByOrNull { installedAppAvgUsageMs[it] ?: 0L } ?: installedMatches.first()
        val bestName = installedAppNames[bestPkg] ?: bestPkg
        val formattedText = raw.text.replace("{app_name}", bestName)
        return CoachAction(
            type = raw.type,
            text = formattedText,
            link = "",
            resolvedPackage = bestPkg,
            resolvedAppName = bestName,
        )
    }
}
