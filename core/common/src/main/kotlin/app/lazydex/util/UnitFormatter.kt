package app.lazydex.util

import java.util.Locale

private val INVARIANT_UNITS = setOf("series", "species")

fun pluralizeUnit(unit: String): String {
    val trimmed = unit.trim()
    if (trimmed.isEmpty()) return ""

    val lower = trimmed.lowercase(Locale.ROOT)
    if (lower in INVARIANT_UNITS || lower.endsWith("s")) return trimmed

    val isAllCaps = trimmed.length > 1 && trimmed.all { !it.isLetter() || it.isUpperCase() }
    fun cased(suffix: String): String = if (isAllCaps) suffix.uppercase(Locale.ROOT) else suffix

    return when {
        lower == "quiz" ->
            trimmed + cased("zes")
        lower.endsWith("x") || lower.endsWith("z") || lower.endsWith("ch") || lower.endsWith("sh") ->
            trimmed + cased("es")
        lower.length >= 2 && lower.endsWith("y") && lower[lower.length - 2] !in "aeiou" ->
            trimmed.dropLast(1) + cased("ies")
        else ->
            trimmed + cased("s")
    }
}
