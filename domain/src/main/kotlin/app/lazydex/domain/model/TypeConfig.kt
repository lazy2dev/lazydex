package app.lazydex.domain.model

enum class LengthUnit {
    CHARS,
    WORDS
}

data class TypeConfig(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val icon: String? = null,
    val unitName: String? = null,
    val secondaryUnitName: String? = null,
    val actionVerb: String? = null,
    val hasSecondaryProgress: Boolean? = null,
    val hasCharEstimate: Boolean? = null,
    val hasAudioSpeed: Boolean? = null,
    val lengthUnit: LengthUnit? = null,
    val sortOrder: Int = 0,
    val isBuiltIn: Boolean = true,
    val isHidden: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

data class ResolvedTypeConfig(
    val typeId: String,
    val topLevelId: String,
    val displayName: String,
    val icon: String,
    val unitName: String,
    val secondaryUnitName: String?,
    val actionVerb: String,
    val hasSecondaryProgress: Boolean = false,
    val hasCharEstimate: Boolean,
    val hasAudioSpeed: Boolean,
    val lengthUnit: LengthUnit
)

fun validateTypeName(
    name: String,
    existingTypes: List<TypeConfig>,
    editingId: String? = null,
): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "Type name cannot be empty"
    val builtInReserved = MediaType.entries.any { builtIn ->
        (builtIn.name.equals(trimmed, ignoreCase = true) ||
            builtIn.displayName.equals(trimmed, ignoreCase = true)) &&
            !builtIn.name.equals(editingId, ignoreCase = true)
    }
    if (builtInReserved) return "\"$trimmed\" is a reserved built-in type name"
    val duplicate = existingTypes.any {
        it.name.trim().equals(trimmed, ignoreCase = true) && !it.id.equals(editingId, ignoreCase = true)
    }
    if (duplicate) return "A type named \"$trimmed\" already exists"
    return null
}
