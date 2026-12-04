package com.focus.app.core.onboarding

import com.google.gson.annotations.SerializedName
import javax.inject.Inject
import javax.inject.Singleton

data class ExamStoryItem(
    val hasStats: Boolean = false,
    val appeared: Int = 0,
    val seats: Int = 0,
    val sittingYear: Int = 0,
    val statsStudents: String = "",
    val statsSeats: String = "",
)

data class ExamStoryStatsRoot(
    val hoursByScreen: Map<String, Int> = emptyMap(),
    val chanceMaxPct: Int = 10,
    val noStatsExams: List<String> = emptyList(),
    val exams: Map<String, ExamStoryItem> = emptyMap(),
)

/**
 * Exact basis-point Exam Story formula ported from assets/onboarding/exam_story_stats.json (OB_EXAM_STORY_V1).
 */
@Singleton
class ExamStoryStatsEngine @Inject constructor() {

    fun computeChanceLabel(
        appeared: Int,
        seats: Int,
        chanceMaxPct: Int = 10,
    ): String? {
        if (appeared <= 0 || seats <= 0) return null
        val bp = (seats.toLong() * 10_000L) / appeared.toLong()
        if (bp < 100L) {
            return "Less than 1%"
        }
        val roundedPct = ((bp + 50L) / 100L).toInt()
        return if (roundedPct <= chanceMaxPct) "Only $roundedPct%" else null
    }

    fun yearWord(
        sittingYear: Int,
        currentYear: Int,
    ): String? {
        return when (sittingYear) {
            currentYear -> "this year"
            currentYear - 1 -> "last year"
            else -> null
        }
    }

    fun projectedHoursPerDay(
        screenBucketKey: String,
        hoursByScreen: Map<String, Int>,
    ): Int {
        return hoursByScreen[screenBucketKey] ?: when (screenBucketKey) {
            "lt3" -> 2
            "h3_6" -> 6
            "h6_9" -> 9
            "h9_12", "h12p" -> 12
            else -> 6
        }
    }
}
