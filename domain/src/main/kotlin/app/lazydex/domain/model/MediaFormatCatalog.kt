package app.lazydex.domain.model

/**
 * Single source of truth for built-in media formats across domain, data, AniList sync, and UI.
 *
 * Anime formats align 1:1 with AniList's `MediaFormat` enum (`TV`, `TV_SHORT`, `MOVIE`, `SPECIAL`,
 * `OVA`, `ONA`, `MUSIC`). Manga retains `MANHWA`/`MANHUA` alongside `MANGA`/`ONE_SHOT` for local
 * DB, backup, and card badge compatibility; origin-aware editors derive those from `countryOfOrigin`.
 */
object MediaFormatCatalog {

    val formatsByType: Map<String, List<TypeConfig>> = mapOf(
        "NOVEL" to listOf(
            TypeConfig(id = "LIGHT_NOVEL", parentId = "NOVEL", name = "Light Novel", unitName = "Volume", sortOrder = 0),
            TypeConfig(id = "WEB_NOVEL", parentId = "NOVEL", name = "Web Novel", unitName = "Chapter", sortOrder = 1),
        ),
        "MANGA" to listOf(
            TypeConfig(id = "MANGA", parentId = "MANGA", name = "Manga", unitName = "Volume", sortOrder = 0),
            TypeConfig(id = "MANHWA", parentId = "MANGA", name = "Manhwa", unitName = "Chapter", sortOrder = 1),
            TypeConfig(id = "MANHUA", parentId = "MANGA", name = "Manhua", unitName = "Chapter", sortOrder = 2),
            TypeConfig(id = "ONE_SHOT", parentId = "MANGA", name = "One Shot", unitName = "Chapter", sortOrder = 3),
        ),
        "ANIME" to listOf(
            TypeConfig(id = "TV", parentId = "ANIME", name = "TV Series", unitName = "Episode", sortOrder = 0),
            TypeConfig(id = "TV_SHORT", parentId = "ANIME", name = "TV Short", unitName = "Episode", sortOrder = 1),
            TypeConfig(id = "MOVIE", parentId = "ANIME", name = "Movie", unitName = "Minute", sortOrder = 2),
            TypeConfig(id = "SPECIAL", parentId = "ANIME", name = "Special", unitName = "Episode", sortOrder = 3),
            TypeConfig(id = "OVA", parentId = "ANIME", name = "OVA", unitName = "Episode", sortOrder = 4),
            TypeConfig(id = "ONA", parentId = "ANIME", name = "ONA", unitName = "Episode", sortOrder = 5),
            TypeConfig(id = "MUSIC", parentId = "ANIME", name = "Music", unitName = "Episode", sortOrder = 6),
        ),
        "GAME" to listOf(
            TypeConfig(id = "PC", parentId = "GAME", name = "PC", unitName = "Hour", sortOrder = 0),
            TypeConfig(id = "ANDROID", parentId = "GAME", name = "Android", unitName = "Hour", sortOrder = 1),
            TypeConfig(id = "CONSOLE", parentId = "GAME", name = "Console", unitName = "Hour", sortOrder = 2),
            TypeConfig(id = "WEB", parentId = "GAME", name = "Web", unitName = "Hour", sortOrder = 3),
            TypeConfig(id = "CROSS_PLATFORM", parentId = "GAME", name = "Cross Platform", unitName = "Hour", sortOrder = 4),
        ),
    )

    val allFormats: List<TypeConfig> = formatsByType.values.flatten()

    val ANIME_FORMAT_IDS: Set<String> = formatsByType.getValue("ANIME").map { it.id }.toSet()

    fun formatsForType(typeId: String): List<TypeConfig> =
        formatsByType[typeId.uppercase()].orEmpty()

    fun formatPairsForMediaType(type: MediaType): List<Pair<String, String>> =
        formatsForType(type.name).map { it.id to it.name }
}
