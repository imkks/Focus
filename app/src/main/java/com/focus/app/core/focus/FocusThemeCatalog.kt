package com.focus.app.core.focus

data class FocusSanctuaryTheme(
    val id: String,
    val title: String,
    val assetFileName: String? = null,
)

object FocusThemeCatalog {
    const val DEFAULT_THEME_ID = "nocturnal_aurora"

    val allThemes: List<FocusSanctuaryTheme> = listOf(
        FocusSanctuaryTheme(DEFAULT_THEME_ID, "Nocturnal Aurora", null),
        FocusSanctuaryTheme("1_cafe", "Cozy Cafe", "1_cafe.jpg"),
        FocusSanctuaryTheme("2_library", "Quiet Library", "2_library.jpg"),
        FocusSanctuaryTheme("3_study_desk", "Study Desk", "3_study_desk.jpg"),
        FocusSanctuaryTheme("8_pink_petal_room", "Sakura Room", "8_pink_petal_room.jpg"),
        FocusSanctuaryTheme("12_mountain_range", "Mountain Range", "12_mountain_range.jpg"),
        FocusSanctuaryTheme("13_leaf_canopy", "Leaf Canopy", "13_leaf_canopy.jpg"),
        FocusSanctuaryTheme("14_ocean_waves", "Ocean Waves", "14_ocean_waves.jpg"),
        FocusSanctuaryTheme("15_pine_forest", "Pine Forest", "15_pine_forest.jpg"),
        FocusSanctuaryTheme("16_green_hills", "Green Hills", "16_green_hills.jpg"),
        FocusSanctuaryTheme("17_sunset_peak", "Sunset Peak", "17_sunset_peak.jpg"),
        FocusSanctuaryTheme("18_cherry_blossom", "Cherry Blossom", "18_cherry_blossom.jpg"),
        FocusSanctuaryTheme("19_moonlit_field", "Moonlit Field", "19_moonlit_field.jpg"),
    )

    fun findById(id: String?): FocusSanctuaryTheme {
        return allThemes.firstOrNull { it.id == id } ?: allThemes.first()
    }
}
