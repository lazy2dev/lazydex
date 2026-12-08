package app.lazydex.domain.model

import app.lazydex.util.UrlNormalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class MediaItem(
    val id: String,
    val type: String = "NOVEL",
    val format: String = "",
    val countryOfOrigin: String? = null,
    val title: String,
    val alternativeTitles: List<String> = emptyList(),
    val sourceUrl: String? = null,
    val coverImagePath: String = "",
    val coverImageUrl: String? = null,
    val currentProgress: Int = 0,
    val totalItems: Int? = null,
    val progress: Double = currentProgress.toDouble(),
    val progressTotal: Double? = totalItems?.toDouble(),
    val secondaryProgress: Double = 0.0,
    val secondaryProgressTotal: Double? = null,
    val actionOverride: String? = null,
    val avgChapterLength: Int? = null,
    val lengthUnitOverride: String? = null,
    val playbackSpeed: Double = 1.0,
    val userStatus: UserStatus,
    val rating: Double? = null,
    val notes: String = "",
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val author: String = "",
    val description: String = "",
    val startDate: Long? = null,
    val endDate: Long? = null,
    val lastUpdated: Long,
    val dateAdded: Long,
    val extraData: String = "{}",
    val deletedAt: Long? = null,
    val isDeleted: Boolean = deletedAt != null,
    val isAdult: Boolean = false,
    val repeat: Int = 0,
    val durationMinutes: Int? = null,
    val averageScore: Int? = null
) {
    val typeId: String get() = when {
        format.equals("MANHWA", ignoreCase = true) || (type.equals("MANGA", ignoreCase = true) && countryOfOrigin.equals("KR", ignoreCase = true)) -> "typ_manhwa"
        format.equals("MANHUA", ignoreCase = true) || (type.equals("MANGA", ignoreCase = true) && (countryOfOrigin.equals("CN", ignoreCase = true) || countryOfOrigin.equals("TW", ignoreCase = true))) -> "typ_manhua"
        format.equals("LIGHT_NOVEL", ignoreCase = true) -> "typ_novel_ln"
        format.equals("WEB_NOVEL", ignoreCase = true) && countryOfOrigin.equals("KR", ignoreCase = true) -> "typ_novel_kr"
        format.equals("WEB_NOVEL", ignoreCase = true) -> "typ_novel_cn"
        type.equals("MOVIE", ignoreCase = true) -> "typ_movie"
        type.equals("TV", ignoreCase = true) -> "typ_tv"
        type.equals("MANGA", ignoreCase = true) -> "typ_manga"
        type.equals("ANIME", ignoreCase = true) -> "typ_anime"
        type.equals("GAME", ignoreCase = true) -> "typ_game"
        else -> "typ_novel"
    }

    val mediaType: MediaType get() = when (type.uppercase()) {
        "MANGA" -> MediaType.MANGA
        "ANIME" -> MediaType.ANIME
        "GAME" -> MediaType.GAME
        "MOVIE" -> MediaType.MOVIE
        "TV" -> MediaType.TV
        else -> MediaType.NOVEL
    }

    val unitName: String get() = when (type.uppercase()) {
        "NOVEL", "MANGA" -> "Chapter"
        "ANIME" -> if (format.uppercase() == "MOVIE") "Minute" else "Episode"
        "MOVIE" -> "Movie"
        "TV" -> "Episode"
        "GAME" -> "Hour"
        else -> "Item"
    }

    val actionVerb: String get() = when (type.uppercase()) {
        "NOVEL", "MANGA" -> "Read"
        "ANIME", "MOVIE", "TV" -> "Watch"
        "GAME" -> "Play"
        else -> "Consume"
    }

    val displayFormat: String get() = when {
        type.equals("MANGA", ignoreCase = true) && countryOfOrigin.equals("KR", ignoreCase = true) -> "Manhwa"
        type.equals("MANGA", ignoreCase = true) && (countryOfOrigin.equals("CN", ignoreCase = true) || countryOfOrigin.equals("TW", ignoreCase = true)) -> "Manhua"
        format.isNotBlank() -> format.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        else -> type.lowercase().replaceFirstChar { it.uppercase() }
    }

    fun matchesFormat(formatId: String?): Boolean {
        if (formatId == null) return true
        val target = formatId.uppercase()
        val c = countryOfOrigin?.uppercase()
        val fmt = format.uppercase()
        val typ = type.uppercase()

        return when (target) {
            "MANHWA" -> fmt == "MANHWA" || (typ == "MANGA" && c == "KR")
            "MANHUA" -> fmt == "MANHUA" || (typ == "MANGA" && (c == "CN" || c == "TW"))
            "MANGA" -> (typ == "MANGA" || fmt == "MANGA") && c != "KR" && c != "CN" && c != "TW" && fmt != "ONE_SHOT"
            "ONE_SHOT" -> fmt == "ONE_SHOT"
            "LIGHT_NOVEL" -> fmt == "LIGHT_NOVEL" || (typ == "NOVEL" && c != "KR" && c != "CN") || (fmt == "NOVEL" && c != "KR" && c != "CN")
            "WEB_NOVEL" -> fmt == "WEB_NOVEL" || ((typ == "NOVEL" || fmt == "NOVEL") && (c == "KR" || c == "CN"))
            "TV" -> fmt in listOf("TV", "TV_SHORT", "ONA")
            "OVA" -> fmt in listOf("OVA", "SPECIAL")
            "MOVIE" -> fmt == "MOVIE"
            else -> fmt == target || typeId.equals(target, ignoreCase = true)
        }
    }

    constructor(
        id: String,
        mediaType: MediaType,
        title: String,
        alternativeTitles: List<String> = emptyList(),
        sourceUrl: String? = null,
        coverImagePath: String = "",
        coverImageUrl: String? = null,
        currentProgress: Int = 0,
        totalItems: Int? = null,
        userStatus: UserStatus,
        rating: Double? = null,
        notes: String = "",
        genres: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        author: String = "",
        description: String = "",
        startDate: Long? = null,
        endDate: Long? = null,
        lastUpdated: Long = System.currentTimeMillis(),
        dateAdded: Long = System.currentTimeMillis(),
        extraData: String = "{}",
        isDeleted: Boolean = false,
        isAdult: Boolean = false,
        repeat: Int = 0,
        durationMinutes: Int? = null,
        averageScore: Int? = null
    ) : this(
        id = id,
        type = when (mediaType) {
            MediaType.NOVEL -> "NOVEL"
            MediaType.MANGA -> "MANGA"
            MediaType.ANIME -> "ANIME"
            MediaType.MOVIE -> "MOVIE"
            MediaType.TV -> "TV"
            MediaType.GAME -> "GAME"
        },
        format = when (mediaType) {
            MediaType.NOVEL -> "NOVEL"
            MediaType.MANGA -> "MANGA"
            MediaType.MOVIE -> "MOVIE"
            MediaType.TV -> "TV"
            MediaType.ANIME -> "TV"
            MediaType.GAME -> "PC"
        },
        countryOfOrigin = null,
        title = title,
        alternativeTitles = alternativeTitles,
        sourceUrl = sourceUrl,
        coverImagePath = coverImagePath,
        coverImageUrl = coverImageUrl,
        currentProgress = currentProgress,
        totalItems = totalItems,
        progress = currentProgress.toDouble(),
        progressTotal = totalItems?.toDouble(),
        userStatus = userStatus,
        rating = rating,
        notes = notes,
        genres = genres,
        tags = tags,
        author = author,
        description = description,
        startDate = startDate,
        endDate = endDate,
        lastUpdated = lastUpdated,
        dateAdded = dateAdded,
        extraData = extraData,
        deletedAt = if (isDeleted) lastUpdated else null,
        isDeleted = isDeleted,
        isAdult = isAdult,
        repeat = repeat,
        durationMinutes = durationMinutes,
        averageScore = averageScore
    )

    constructor(
        id: String,
        typeId: String,
        title: String,
        alternativeTitles: List<String> = emptyList(),
        sourceUrl: String? = null,
        coverImagePath: String = "",
        coverImageUrl: String? = null,
        currentProgress: Int = 0,
        totalItems: Int? = null,
        progress: Double = currentProgress.toDouble(),
        progressTotal: Double? = totalItems?.toDouble(),
        secondaryProgress: Double = 0.0,
        secondaryProgressTotal: Double? = null,
        actionOverride: String? = null,
        avgChapterLength: Int? = null,
        lengthUnitOverride: String? = null,
        playbackSpeed: Double = 1.0,
        userStatus: UserStatus,
        rating: Double? = null,
        notes: String = "",
        genres: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        author: String = "",
        description: String = "",
        startDate: Long? = null,
        endDate: Long? = null,
        lastUpdated: Long = System.currentTimeMillis(),
        dateAdded: Long = System.currentTimeMillis(),
        extraData: String = "{}",
        deletedAt: Long? = null,
        isDeleted: Boolean = deletedAt != null,
        isAdult: Boolean = false,
        averageScore: Int? = null,
        mediaType: MediaType = resolveMediaType(typeId)
    ) : this(
        id = id,
        type = when (mediaType) {
            MediaType.NOVEL -> "NOVEL"
            MediaType.MANGA -> "MANGA"
            MediaType.ANIME -> "ANIME"
            MediaType.MOVIE -> "MOVIE"
            MediaType.TV -> "TV"
            MediaType.GAME -> "GAME"
        },
        format = when {
            typeId.contains("manhwa", ignoreCase = true) -> "MANHWA"
            typeId.contains("manhua", ignoreCase = true) -> "MANHUA"
            typeId.contains("cn", ignoreCase = true) -> "WEB_NOVEL"
            typeId.contains("kr", ignoreCase = true) -> "WEB_NOVEL"
            typeId.contains("ln", ignoreCase = true) -> "LIGHT_NOVEL"
            mediaType == MediaType.MOVIE -> "MOVIE"
            mediaType == MediaType.TV -> "TV"
            mediaType == MediaType.GAME -> "PC"
            else -> ""
        },
        countryOfOrigin = when {
            typeId.contains("cn", ignoreCase = true) || typeId.contains("manhua", ignoreCase = true) -> "CN"
            typeId.contains("kr", ignoreCase = true) || typeId.contains("manhwa", ignoreCase = true) -> "KR"
            typeId.contains("jp", ignoreCase = true) -> "JP"
            else -> null
        },
        title = title,
        alternativeTitles = alternativeTitles,
        sourceUrl = sourceUrl,
        coverImagePath = coverImagePath,
        coverImageUrl = coverImageUrl,
        currentProgress = currentProgress,
        totalItems = totalItems,
        progress = progress,
        progressTotal = progressTotal,
        secondaryProgress = secondaryProgress,
        secondaryProgressTotal = secondaryProgressTotal,
        actionOverride = actionOverride,
        avgChapterLength = avgChapterLength,
        lengthUnitOverride = lengthUnitOverride,
        playbackSpeed = playbackSpeed,
        userStatus = userStatus,
        rating = rating,
        notes = notes,
        genres = genres,
        tags = tags,
        author = author,
        description = description,
        startDate = startDate,
        endDate = endDate,
        lastUpdated = lastUpdated,
        dateAdded = dateAdded,
        extraData = extraData,
        deletedAt = deletedAt,
        isDeleted = isDeleted,
        isAdult = isAdult,
        averageScore = averageScore
    )

    val extraMap: Map<String, String> by lazy(LazyThreadSafetyMode.NONE) {
        if (extraData.isBlank() || extraData == "{}") {
            emptyMap()
        } else {
            try {
                val root = Json.parseToJsonElement(extraData).jsonObject
                root.mapNotNull { (k, v) ->
                    v.jsonPrimitive.contentOrNull?.let { k to it }
                }.toMap()
            } catch (e: Exception) {
                emptyMap()
            }
        }
    }

    val anilistId: Long? get() = getExtra("anilist_id")?.toLongOrNull()
    val malId: Long? get() = getExtra("mal_id")?.toLongOrNull()
    val simklId: Long? get() = getExtra("simkl_id")?.toLongOrNull()
    val isVolumesEnabled: Boolean get() =
        getExtra("volumes_enabled") == "true" ||
        secondaryProgress > 0.0 ||
        (secondaryProgressTotal != null && secondaryProgressTotal > 0.0)

    fun getExtra(key: String): String? = extraMap[key]

    fun withExtra(key: String, value: String): MediaItem {
        val json = try {
            val current = if (extraData.isNotBlank() && extraData != "{}") {
                Json.parseToJsonElement(extraData).jsonObject.toMutableMap()
            } else {
                mutableMapOf()
            }
            current[key] = JsonPrimitive(value)
            JsonObject(current).toString()
        } catch (e: Exception) {
            buildJsonObject { put(key, value) }.toString()
        }
        return copy(extraData = json)
    }

    fun withoutExtra(key: String): MediaItem {
        if (extraData.isBlank() || extraData == "{}") return this
        val json = try {
            val current = Json.parseToJsonElement(extraData).jsonObject.toMutableMap()
            current.remove(key)
            if (current.isEmpty()) "{}" else JsonObject(current).toString()
        } catch (e: Exception) {
            extraData
        }
        return copy(extraData = json)
    }

    fun normalize(): MediaItem {
        val normalizedUrl = sourceUrl?.takeIf { it.isNotBlank() }?.let { UrlNormalizer.normalize(it) }
        val safeCoverUrl = coverImageUrl?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
        val safeTotal = totalItems?.takeIf { it >= 0 }
        val safeProgress = when {
            currentProgress < 0 -> 0
            safeTotal != null && currentProgress > safeTotal -> safeTotal
            else -> currentProgress
        }
        val safeDoubleTotal = progressTotal?.takeIf { it >= 0.0 } ?: safeTotal?.toDouble()
        val safeDoubleProgress = when {
            progress < 0.0 -> 0.0
            safeDoubleTotal != null && progress > safeDoubleTotal -> safeDoubleTotal
            else -> if (progress == 0.0 && safeProgress > 0) safeProgress.toDouble() else progress
        }
        val safeRating = rating?.coerceIn(0.0, 10.0)
        return copy(
            title = title.trim().ifBlank { "Untitled" },
            alternativeTitles = alternativeTitles.map { it.trim() }.filter { it.isNotBlank() },
            sourceUrl = normalizedUrl,
            coverImagePath = coverImagePath.trim(),
            coverImageUrl = safeCoverUrl,
            currentProgress = safeProgress,
            totalItems = safeTotal,
            progress = safeDoubleProgress,
            progressTotal = safeDoubleTotal,
            playbackSpeed = playbackSpeed.coerceIn(0.1, 4.0),
            rating = safeRating,
            notes = notes.trim(),
            genres = normalizeGenreList(genres),
            tags = normalizeGenreList(tags),
            author = author.trim(),
            description = description.trim(),
            startDate = startDate?.takeIf { it > 0 },
            endDate = endDate?.takeIf { it > 0 }
        )
    }

    val hasSecondaryProgress: Boolean get() = when {
        type.equals("MANGA", ignoreCase = true) -> true
        type.equals("NOVEL", ignoreCase = true) ->
            format.equals("LIGHT_NOVEL", ignoreCase = true) ||
                secondaryProgress > 0.0 ||
                (secondaryProgressTotal != null && secondaryProgressTotal > 0.0)
        else -> false
    }

    fun hasProgressIncreasedFrom(old: MediaItem): Boolean {
        val primaryIncreased = progress > old.progress + 1e-6 || currentProgress > old.currentProgress
        val secondaryIncreased = hasSecondaryProgress && (secondaryProgress > old.secondaryProgress + 1e-6)
        return primaryIncreased || secondaryIncreased
    }

    fun hasUserdataChangedFrom(old: MediaItem): Boolean {
        if (userStatus != old.userStatus) return true
        if (kotlin.math.abs(progress - old.progress) > 1e-6) return true
        if (currentProgress != old.currentProgress) return true
        if (hasSecondaryProgress && kotlin.math.abs(secondaryProgress - old.secondaryProgress) > 1e-6) return true
        if (rating != old.rating) return true
        if (notes.trim() != old.notes.trim()) return true
        if (repeat != old.repeat) return true
        if (startDate != old.startDate) return true
        if (endDate != old.endDate) return true
        return false
    }

    fun hasItemDataChangedFrom(old: MediaItem): Boolean {
        if (title.trim() != old.title.trim()) return true
        if (type != old.type) return true
        if (format != old.format) return true
        if (countryOfOrigin != old.countryOfOrigin) return true
        if (alternativeTitles != old.alternativeTitles) return true
        if (sourceUrl?.trim() != old.sourceUrl?.trim()) return true
        if (coverImagePath.trim() != old.coverImagePath.trim()) return true
        if (coverImageUrl?.trim() != old.coverImageUrl?.trim()) return true
        if (totalItems != old.totalItems) return true
        if (progressTotal != old.progressTotal) return true
        if (secondaryProgressTotal != old.secondaryProgressTotal) return true
        if (author.trim() != old.author.trim()) return true
        if (description.trim() != old.description.trim()) return true
        if (genres != old.genres) return true
        if (tags != old.tags) return true
        if (isAdult != old.isAdult) return true
        if (averageScore != old.averageScore) return true
        if (durationMinutes != old.durationMinutes) return true
        if (avgChapterLength != old.avgChapterLength) return true
        if (lengthUnitOverride != old.lengthUnitOverride) return true
        if (playbackSpeed != old.playbackSpeed) return true
        if (getExtra("banner_image") != old.getExtra("banner_image")) return true
        return false
    }

    companion object {
        fun bannerExtraData(bannerImage: String?): String =
            if (!bannerImage.isNullOrBlank()) buildJsonObject { put("banner_image", bannerImage) }.toString()
            else "{}"

        fun normalizeGenreList(list: List<String>): List<String> {
            val seen = mutableSetOf<String>()
            return list.map {
                it.trim().replace('_', ' ').replace(Regex("\\s+"), " ")
            }.filter { it.isNotBlank() }
             .filter { seen.add(it.lowercase().replace(" ", "")) }
        }
    }
}
