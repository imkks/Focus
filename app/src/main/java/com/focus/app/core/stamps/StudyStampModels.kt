package com.focus.app.core.stamps

import com.focus.app.core.config.FocusDefaults

enum class StudyStampShape(val key: String) {
    SCALLOPED("Scalloped"),
    CIRCLE("Circle"),
    SQUARE("Square"),
    TICKET("Ticket"),
    ;

    fun formatValue(borderless: Boolean): String {
        return if (borderless) "$key:borderless" else key
    }

    companion object {
        fun parse(raw: String): Pair<StudyStampShape, Boolean> {
            val borderless = raw.endsWith(":borderless")
            val base = raw.removeSuffix(":borderless")
            val shape = entries.firstOrNull { it.key.equals(base, ignoreCase = true) } ?: SCALLOPED
            return shape to borderless
        }
    }
}

/**
 * Exact 7 ColorMatrix (4x5 = 20 floats) presets for Study Stamps.
 */
enum class StudyStampFilter(
    val key: String,
    val colorMatrix20: FloatArray,
) {
    ORIGINAL(
        "Original",
        floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    WARM(
        "Warm",
        floatArrayOf(
            1.12f, 0f, 0f, 0f, 10f,
            0f, 1.04f, 0f, 0f, 4f,
            0f, 0f, 0.88f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    VINTAGE(
        "Vintage",
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    MONO(
        "Mono",
        floatArrayOf(
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    COOL(
        "Cool",
        floatArrayOf(
            0.90f, 0f, 0f, 0f, -6f,
            0f, 1.02f, 0f, 0f, 2f,
            0f, 0f, 1.15f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    GRAINY(
        "Grainy",
        floatArrayOf(
            1.15f, 0f, 0f, 0f, -12f,
            0f, 1.15f, 0f, 0f, -12f,
            0f, 0f, 1.10f, 0f, -10f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    TV(
        "Tv",
        floatArrayOf(
            1.20f, 0f, 0f, 0f, -18f,
            0f, 1.05f, 0f, 0f, -8f,
            0f, 0f, 1.25f, 0f, -15f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    ;

    companion object {
        fun fromKey(key: String): StudyStampFilter {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ORIGINAL
        }
    }
}

object StudyStampRules {
    fun sanitizeCaption(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length <= FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH) {
            trimmed
        } else {
            trimmed.substring(0, FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH)
        }
    }
}
