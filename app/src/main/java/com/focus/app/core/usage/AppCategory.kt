package com.focus.app.core.usage

/**
 * Authoritative app usage categories matching Regain's LB1/a enum.
 */
enum class AppCategory(val raw: String, val label: String) {
    DISTRACTING("distracting", "Distracting"),
    PRODUCTIVE("productive", "Productive"),
    NON_DISTRACTING("non_distracting", "Non-Distracting"),
    IGNORE_APP_USAGE("ignore_app_usage", "Ignored"),
    ;

    companion object {
        fun fromRaw(value: String?): AppCategory {
            if (value == null) return NON_DISTRACTING
            return entries.firstOrNull { it.raw.equals(value.trim(), ignoreCase = true) }
                ?: NON_DISTRACTING
        }
    }
}
