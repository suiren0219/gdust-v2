package com.menglimi.gdust.v2.data

/** Stable preference keys shared by backup import and UI enum adapters. */
internal object AppearanceStorageContract {
    private val themeModes = setOf("SYSTEM", "LIGHT", "DARK")
    private val materialStyles = setOf("SOFT", "LIQUID", "FROSTED", "TINTED_GLASS", "CRYSTAL_RIM", "PAPER_FLAT", "NONE")
    private val refractions = setOf("OFF", "WEAK", "DEFAULT", "STRONG", "EXTREME")
    private val cardTextColors = setOf("COLORFUL", "SOLID")

    fun themeMode(value: String?): String = normalize(value, themeModes, "SYSTEM")
    fun materialStyle(value: String?): String = normalize(value, materialStyles, "SOFT")
    fun cardRefraction(value: String?): String = normalize(value, refractions, "DEFAULT")
    fun cardTextColor(value: String?): String = normalize(value, cardTextColors, "COLORFUL")

    private fun normalize(value: String?, allowed: Set<String>, fallback: String): String =
        value?.uppercase()?.takeIf { it in allowed } ?: fallback
}
