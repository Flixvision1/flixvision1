package com.example.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter

/**
 * Reads an Internet Archive JSON value that may arrive as a string, number, boolean, null,
 * or single/multi-element array (e.g., `year`, `title`, `size`, `private`, `length`) safely
 * without reflection, `@JsonQualifier`, or untyped `Any`.
 */
private fun JsonReader.readFlexibleStringOrNull(): String? = when (peek()) {
    JsonReader.Token.NULL -> {
        nextNull<Unit>()
        null
    }
    JsonReader.Token.STRING, JsonReader.Token.NUMBER -> nextString().trim().ifEmpty { null }
    JsonReader.Token.BOOLEAN -> nextBoolean().toString()
    JsonReader.Token.BEGIN_ARRAY -> {
        var first: String? = null
        beginArray()
        while (hasNext()) {
            val candidate = when (peek()) {
                JsonReader.Token.STRING, JsonReader.Token.NUMBER -> nextString().trim().ifEmpty { null }
                JsonReader.Token.BOOLEAN -> nextBoolean().toString()
                else -> {
                    skipValue()
                    null
                }
            }
            if (first == null && candidate != null) first = candidate
        }
        endArray()
        first
    }
    else -> {
        skipValue()
        null
    }
}

@JsonClass(generateAdapter = true)
data class ArchiveSearchResponseDto(
    @Json(name = "response") val response: ArchiveSearchBodyDto? = null
)

@JsonClass(generateAdapter = true)
data class ArchiveSearchBodyDto(
    @Json(name = "numFound") val numFound: Int = 0,
    @Json(name = "start") val start: Int = 0,
    @Json(name = "docs") val docs: List<ArchiveDocDto> = emptyList()
)

data class ArchiveDocDto(
    val identifier: String? = null,
    val title: String? = null,
    val year: String? = null,
    val date: String? = null,
    val downloads: String? = null,
    val mediatype: String? = null
)

@JsonClass(generateAdapter = true)
data class ArchiveMetadataResponseDto(
    @Json(name = "metadata") val metadata: ArchiveItemMetadataDto? = null,
    @Json(name = "files") val files: List<ArchiveFileDto> = emptyList(),
    @Json(name = "is_dark") val isDark: Boolean? = null
)

data class ArchiveItemMetadataDto(
    val identifier: String? = null,
    val title: String? = null,
    val year: String? = null,
    val date: String? = null,
    val mediatype: String? = null,
    val accessRestrictedItem: String? = null
)

data class ArchiveFileDto(
    val name: String? = null,
    val source: String? = null,
    val format: String? = null,
    val size: String? = null,
    val length: String? = null,
    val width: String? = null,
    val height: String? = null,
    val isPrivate: String? = null
) {
    val sizeBytes: Long get() = size?.toLongOrNull() ?: 0L
    val heightPx: Int get() = height?.toDoubleOrNull()?.toInt() ?: 0
    val widthPx: Int get() = width?.toDoubleOrNull()?.toInt() ?: 0
    val lengthSeconds: Double get() = parseArchiveLengthSeconds(length)
    val restricted: Boolean get() = isPrivate.equals("true", ignoreCase = true) || isPrivate == "1"

    private fun parseArchiveLengthSeconds(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        raw.toDoubleOrNull()?.let { return it }
        val parts = raw.split(':')
        if (parts.size !in 2..3) return 0.0
        val nums = parts.map { it.toDoubleOrNull() ?: return 0.0 }
        return if (nums.size == 3) {
            nums[0] * 3600.0 + nums[1] * 60.0 + nums[2]
        } else {
            nums[0] * 60.0 + nums[1]
        }
    }
}

object ArchiveDocDtoAdapter : JsonAdapter<ArchiveDocDto>() {
    private val options = JsonReader.Options.of(
        "identifier",
        "title",
        "year",
        "date",
        "downloads",
        "mediatype"
    )

    override fun fromJson(reader: JsonReader): ArchiveDocDto? {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return null
        }
        var identifier: String? = null
        var title: String? = null
        var year: String? = null
        var date: String? = null
        var downloads: String? = null
        var mediatype: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.selectName(options)) {
                0 -> identifier = reader.readFlexibleStringOrNull()
                1 -> title = reader.readFlexibleStringOrNull()
                2 -> year = reader.readFlexibleStringOrNull()
                3 -> date = reader.readFlexibleStringOrNull()
                4 -> downloads = reader.readFlexibleStringOrNull()
                5 -> mediatype = reader.readFlexibleStringOrNull()
                -1 -> {
                    reader.skipName()
                    reader.skipValue()
                }
            }
        }
        reader.endObject()
        return ArchiveDocDto(identifier, title, year, date, downloads, mediatype)
    }

    override fun toJson(writer: JsonWriter, value: ArchiveDocDto?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        writer.beginObject()
        writer.name("identifier").value(value.identifier)
        writer.name("title").value(value.title)
        writer.name("year").value(value.year)
        writer.name("date").value(value.date)
        writer.name("downloads").value(value.downloads)
        writer.name("mediatype").value(value.mediatype)
        writer.endObject()
    }
}

object ArchiveItemMetadataDtoAdapter : JsonAdapter<ArchiveItemMetadataDto>() {
    private val options = JsonReader.Options.of(
        "identifier",
        "title",
        "year",
        "date",
        "mediatype",
        "access-restricted-item"
    )

    override fun fromJson(reader: JsonReader): ArchiveItemMetadataDto? {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return null
        }
        var identifier: String? = null
        var title: String? = null
        var year: String? = null
        var date: String? = null
        var mediatype: String? = null
        var accessRestricted: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.selectName(options)) {
                0 -> identifier = reader.readFlexibleStringOrNull()
                1 -> title = reader.readFlexibleStringOrNull()
                2 -> year = reader.readFlexibleStringOrNull()
                3 -> date = reader.readFlexibleStringOrNull()
                4 -> mediatype = reader.readFlexibleStringOrNull()
                5 -> accessRestricted = reader.readFlexibleStringOrNull()
                -1 -> {
                    reader.skipName()
                    reader.skipValue()
                }
            }
        }
        reader.endObject()
        return ArchiveItemMetadataDto(identifier, title, year, date, mediatype, accessRestricted)
    }

    override fun toJson(writer: JsonWriter, value: ArchiveItemMetadataDto?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        writer.beginObject()
        writer.name("identifier").value(value.identifier)
        writer.name("title").value(value.title)
        writer.name("year").value(value.year)
        writer.name("date").value(value.date)
        writer.name("mediatype").value(value.mediatype)
        writer.name("access-restricted-item").value(value.accessRestrictedItem)
        writer.endObject()
    }
}

object ArchiveFileDtoAdapter : JsonAdapter<ArchiveFileDto>() {
    private val options = JsonReader.Options.of(
        "name",
        "source",
        "format",
        "size",
        "length",
        "width",
        "height",
        "private"
    )

    override fun fromJson(reader: JsonReader): ArchiveFileDto? {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return null
        }
        var name: String? = null
        var source: String? = null
        var format: String? = null
        var size: String? = null
        var length: String? = null
        var width: String? = null
        var height: String? = null
        var isPrivate: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.selectName(options)) {
                0 -> name = reader.readFlexibleStringOrNull()
                1 -> source = reader.readFlexibleStringOrNull()
                2 -> format = reader.readFlexibleStringOrNull()
                3 -> size = reader.readFlexibleStringOrNull()
                4 -> length = reader.readFlexibleStringOrNull()
                5 -> width = reader.readFlexibleStringOrNull()
                6 -> height = reader.readFlexibleStringOrNull()
                7 -> isPrivate = reader.readFlexibleStringOrNull()
                -1 -> {
                    reader.skipName()
                    reader.skipValue()
                }
            }
        }
        reader.endObject()
        return ArchiveFileDto(name, source, format, size, length, width, height, isPrivate)
    }

    override fun toJson(writer: JsonWriter, value: ArchiveFileDto?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        writer.beginObject()
        writer.name("name").value(value.name)
        writer.name("source").value(value.source)
        writer.name("format").value(value.format)
        writer.name("size").value(value.size)
        writer.name("length").value(value.length)
        writer.name("width").value(value.width)
        writer.name("height").value(value.height)
        writer.name("private").value(value.isPrivate)
        writer.endObject()
    }
}
