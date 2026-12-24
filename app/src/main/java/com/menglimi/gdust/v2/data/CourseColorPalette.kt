package com.menglimi.gdust.v2.data

/** Stable course colors shared by the schedule UI and Nexio file export. */
internal object CourseColorPalette {
    private val palette = longArrayOf(
        0xFF4CAF50, 0xFF2196F3, 0xFFFF9800, 0xFFF44336, 0xFFE6B422,
        0xFFE91E63, 0xFF00BCD4, 0xFF3F51B5, 0xFFAB47BC, 0xFF009688, 0xFF673AB7,
    )

    fun argb(name: String): Long = palette[Math.floorMod(name.sumOf { it.code }, palette.size)]
}
