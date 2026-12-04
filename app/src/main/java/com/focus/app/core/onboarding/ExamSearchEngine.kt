package com.focus.app.core.onboarding

import com.google.gson.annotations.SerializedName
import javax.inject.Inject
import javax.inject.Singleton

data class ExamEntry(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val aliases: List<String> = emptyList(),
    val popularity: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
)

/**
 * Pure JVM exam search ranking engine across Regain's 816 bundled exams (seed/exams.json).
 */
@Singleton
class ExamSearchEngine @Inject constructor() {

    fun search(
        query: String,
        exams: List<ExamEntry>,
        limit: Int = 30,
    ): List<ExamEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            return exams.sortedByDescending { it.popularity }.take(limit)
        }

        return exams.asSequence()
            .mapNotNull { exam ->
                val score = scoreExam(q, exam)
                if (score > 0) exam to score else null
            }
            .sortedWith(
                compareByDescending<Pair<ExamEntry, Int>> { it.second }
                    .thenByDescending { it.first.popularity },
            )
            .map { it.first }
            .take(limit)
            .toList()
    }

    private fun scoreExam(q: String, exam: ExamEntry): Int {
        val nameLower = exam.name.lowercase()
        val fullLower = exam.fullName.lowercase()
        val aliasesLower = exam.aliases.map { it.lowercase() }

        return when {
            nameLower == q -> 1000
            nameLower.startsWith(q) -> 500
            fullLower.startsWith(q) -> 350
            aliasesLower.any { it == q || it.startsWith(q) } -> 300
            nameLower.contains(q) || fullLower.contains(q) -> 150
            aliasesLower.any { it.contains(q) } -> 120
            else -> 0
        }
    }
}
